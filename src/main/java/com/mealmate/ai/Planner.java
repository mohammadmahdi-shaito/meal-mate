package com.mealmate.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.mealmate.planning.Inventory;
import com.mealmate.repository.Db;
import com.mealmate.service.KitchenService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import org.springframework.stereotype.Service;
import static com.mealmate.service.Inputs.*;
import static com.mealmate.ai.Catalogue.*;
import static com.mealmate.ai.ToolApi.*;

@Service
class Planner {
    private final Catalogue catalogue;
    private final KitchenService kitchen;
    private final Db db;
    Planner(Catalogue catalogue,KitchenService kitchen,Db db) {
        this.catalogue=catalogue;
        this.kitchen=kitchen;
        this.db=db;
    }

    static final List<String> TYPES = List.of("breakfast","lunch","dinner","snack");
    record Slot(LocalDate date,String type) {}
    record Meal(LocalDate date,String type,int recipeId,String title,int servings,int planId,boolean cooked,List<Inventory.Need> needs) {}
    record Plan(List<Meal> meals,List<Inventory.Use> shopping,Basket.Estimate estimate,BigDecimal budget,
                boolean overBudget,List<Meal> remove,boolean createList) {}
    record Option(Recipe recipe,Inventory stock,List<Inventory.Need> needs,double score) {}

    static List<Integer> ids(JsonNode args,String field) {
        if (!args.has(field)) return List.of();
        var node=args.get(field);
        if (!node.isArray() || node.size()>128) throw new IllegalArgumentException();
        List<Integer> values=new ArrayList<>();
        for (var id:node) {
            if (!id.isInt() || id.intValue()<=0) throw new IllegalArgumentException();
            values.add(id.intValue());
        }
        return values;
    }

    static Map<Slot,Map<String,Object>> indexed(List<Map<String,Object>> rows) {
        Map<Slot,Map<String,Object>> result=new LinkedHashMap<>();
        for (var row:rows) result.put(new Slot(date(row.get("plan_date").toString()),row.get("meal_type").toString()),row);
        return result;
    }

    Map<String,Object> compare(int uid,int id,JsonNode filters) {
        match(List.of(),filters);
        var items=kitchen.items(uid,id).stream().filter(row->!yes(row.get("purchased")))
            .map(row -> new Inventory.Use(number(row.get("ingredient_id")),row.get("name").toString(),
                (BigDecimal)row.get("quantity"),row.get("base_unit").toString())).toList();
        var basket=new Basket(db);
        var swaps=restricted(filters) || !terms(filters,"exclude").isEmpty() ? List.of() : basket.savings(items,kitchen.substitutes());
        return Map.of("shopping",items,"estimate",basket.quote(items),"stores",kitchen.compare(uid,id).get("byStore"),"savings",swaps);
    }

    Plan generate(int uid,JsonNode args) {
        fields(args,"start","end","slots","servings","requested","filters","fixed","remove","allowSwaps",
            "budget","preferCheap","reduceWaste","preferVegetarian","createList","avoidRecipes");
        LocalDate start=date(args.path("start").asText()), end=date(args.path("end").asText());
        int servings=integer(args,"servings",100);
        var slots=terms(args,"slots");
        if (start.isBefore(LocalDate.now()) || end.isBefore(start) || end.isAfter(start.plusDays(31)) ||
            !TYPES.containsAll(slots) || new HashSet<>(slots).size()!=slots.size()) throw new IllegalArgumentException();
        for (String key:List.of("allowSwaps","preferCheap","reduceWaste","preferVegetarian","createList"))
            if (args.has(key) && !args.get(key).isBoolean()) throw new IllegalArgumentException();
        BigDecimal budget=args.has("budget")?decimal(args.get("budget").asText(),BigDecimal.ZERO,new BigDecimal("99999999")):null;
        var existing=indexed(kitchen.plan(uid,start,end));
        var remove=ids(args,"remove");
        List<Meal> removed=new ArrayList<>();
        existing.forEach((slot,row)->{
            if(remove.contains(number(row.get("plan_id")))) removed.add(new Meal(slot.date,slot.type,number(row.get("recipe_id")),
                row.get("title").toString(),number(row.get("servings")),number(row.get("plan_id")),false,List.of()));
        });
        for(int id:remove) if (!existing.entrySet().removeIf(e -> number(e.getValue().get("plan_id"))==id &&
                !yes(e.getValue().get("is_cooked")))) throw new IllegalArgumentException();
        Map<Slot,Integer> fixed=new HashMap<>();
        if(args.has("fixed") && (!args.get("fixed").isArray() || args.get("fixed").size()>128)) throw new IllegalArgumentException();
        for(var item:args.path("fixed")) {
            fields(item,"date","type","recipeId");
            var slot=new Slot(date(item.path("date").asText()),item.path("type").asText());
            if (slot.date.isBefore(start) || slot.date.isAfter(end) || !TYPES.contains(slot.type) ||
                existing.containsKey(slot) || fixed.put(slot,integer(item,"recipeId",Integer.MAX_VALUE))!=null)
                throw new IllegalArgumentException();
        }
        var filters=args.path("filters");
        boolean swaps=args.path("allowSwaps").asBoolean() && !restricted(filters) && terms(filters,"exclude").isEmpty();
        var all=new LinkedHashMap<Integer,Recipe>();
        catalogue.active().forEach(r->all.put(r.id(),r));
        var avoid=ids(args,"avoidRecipes");
        var eligible=match(List.copyOf(all.values()),filters).stream().filter(m->m.gaps().isEmpty())
            .map(Match::recipe).filter(r->!avoid.contains(r.id())).toList();
        var requested=new ArrayList<>(ids(args,"requested"));
        fixed.values().forEach(id -> requested.remove(Integer.valueOf(id)));
        existing.values().forEach(row -> requested.remove(Integer.valueOf(number(row.get("recipe_id")))));

        var stock=new Inventory(kitchen.pantry(uid),kitchen.substitutes());
        var prices=new Basket(db);
        List<Meal> meals=new ArrayList<>();
        Map<Integer,Integer> repeats=new HashMap<>();
        for (LocalDate d=start; !d.isAfter(end); d=d.plusDays(1)) for (String type:TYPES) {
            var slot=new Slot(d,type);
            var row=existing.get(slot);
            Integer pinned=fixed.get(slot);
            if (row==null && pinned==null && !slots.contains(type)) continue;
            if (row!=null && yes(row.get("is_cooked"))) {
                meals.add(new Meal(d,type,number(row.get("recipe_id")),row.get("title").toString(),
                    number(row.get("servings")),number(row.get("plan_id")),true,List.of()));
                continue;
            }
            int count=row==null ? servings : number(row.get("servings"));
            int planId=row==null ? 0 : number(row.get("plan_id"));
            if (row!=null) pinned=number(row.get("recipe_id"));
            Option best=null;
            for (Recipe recipe:eligible) {
                if (pinned!=null ? pinned!=recipe.id() : !requested.isEmpty() && !requested.contains(recipe.id())) continue;
                var simulation=new Inventory(stock);
                var needs=apply(simulation,d,recipe,count,swaps);
                long missing=needs.stream().filter(n->n.missing().signum()>0).count();
                if (missing>0 && filters.path("pantryOnly").asBoolean()) continue;
                var quote=prices.quote(simulation.shopping());
                double costWeight=(budget!=null || args.path("preferCheap").asBoolean()) ? 5 : 0.25;
                boolean meat=recipe.parts().stream().anyMatch(p->p.name().matches("(?i).*(chicken|meat|beef|lamb|fish|pork|turkey|shrimp).*"));
                double score=(args.path("preferVegetarian").asBoolean() && meat ? 40 : 0)
                    +3*missing+simulation.shopping().size()+4*repeats.getOrDefault(recipe.id(),0)
                    -(args.path("reduceWaste").asBoolean(true)?3:0)*(simulation.rescued()-stock.rescued())
                    +(quote.complete()?costWeight*quote.total().doubleValue():1000);
                if (best==null || score<best.score) best=new Option(recipe,simulation,needs,score);
            }
            if (best==null) throw new IllegalArgumentException("No eligible recipe or existing slot conflicts");
            stock=best.stock;
            var r=best.recipe;
            repeats.merge(r.id(),1,Integer::sum);
            if (pinned==null) requested.remove(Integer.valueOf(r.id()));
            meals.add(new Meal(d,type,r.id(),r.title(),count,planId,false,best.needs));
        }
        if (!requested.isEmpty() || meals.isEmpty() && remove.isEmpty()) throw new IllegalArgumentException();
        var quote=prices.quote(stock.shopping());
        return new Plan(meals,stock.shopping(),quote,budget,budget!=null && (!quote.complete() ||
            quote.total().compareTo(budget)>0),removed,args.path("createList").asBoolean());
    }

    static List<Inventory.Need> apply(Inventory stock,LocalDate date,Recipe recipe,int servings,boolean swaps) {
        return recipe.parts().stream().map(p -> stock.allocate(date,p.id(),p.name(),p.unit(),p.quantity(),
            servings,recipe.servings(),swaps)).toList();
    }
}
