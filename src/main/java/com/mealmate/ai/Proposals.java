package com.mealmate.ai;

import com.fasterxml.jackson.databind.*;
import com.mealmate.planning.Inventory;
import com.mealmate.repository.Db;
import com.mealmate.service.KitchenService;
import java.time.LocalDate;
import java.util.*;
import java.math.BigDecimal;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import static com.mealmate.ai.ToolApi.*;
import static com.mealmate.service.Inputs.*;

@Service
class Proposals {
    private final Planner planner;
    private final Catalogue catalogue;
    private final KitchenService kitchen;
    private final Db db;
    private final ObjectMapper json;

    Proposals(Planner planner,Catalogue catalogue,KitchenService kitchen,Db db,ObjectMapper json) {
        this.planner=planner;
        this.catalogue=catalogue;
        this.kitchen=kitchen;
        this.db=db;
        this.json=json;
    }

    record Action(String kind,String label,int id,String quantity,LocalDate expiry,List<Inventory.Need> deductions) {}

    Action action(int uid,JsonNode args) {
        String kind=args.path("kind").asText();
        int id=integer(args,"id",Integer.MAX_VALUE);
        if ("cook".equals(kind)) {
            fields(args,"kind","id","allowSwaps");
            if(args.has("allowSwaps") && !args.get("allowSwaps").isBoolean()) throw new IllegalArgumentException();
            var meal=Optional.ofNullable(db.one("""
                SELECT recipe_id,servings,meal_type,plan_date FROM meal_plan
                WHERE user_id=? AND plan_id=? AND NOT is_cooked
                """,uid,id)).orElseThrow();
            var recipe=catalogue.active().stream().filter(r->r.id()==number(meal.get("recipe_id"))).findFirst().orElseThrow();
            var stock=new Inventory(kitchen.pantry(uid),kitchen.substitutes());
            int servings=number(meal.get("servings"));
            var needs=Planner.apply(stock,LocalDate.now(),recipe,servings,args.path("allowSwaps").asBoolean());
            if (!stock.shopping().isEmpty()) throw new IllegalArgumentException();
            return new Action(kind,"Cook "+recipe.title()+" · "+meal.get("plan_date")+" "+meal.get("meal_type"),
                id,servings+" servings",null,needs);
        }
        if ("add".equals(kind)) {
            fields(args,"kind","id","quantity","expiry");
            var ingredient=Optional.ofNullable(db.one("SELECT name,base_unit FROM ingredient WHERE ingredient_id=?",id)).orElseThrow();
            var amount=quantity(args.path("quantity").asText());
            return new Action(kind,"Add "+ingredient.get("name"),id,amount+" "+ingredient.get("base_unit"),
                optionalDate(args.path("expiry").asText(null)),List.of());
        }
        if ("list_add".equals(kind)) {
            fields(args,"kind","id","quantity","ingredientId");
            int ingredientId=integer(args,"ingredientId",Integer.MAX_VALUE);
            var list=kitchen.list(uid,id);
            if (!yes(list.get("is_active")) || kitchen.items(uid,id).stream()
                    .anyMatch(i->number(i.get("ingredient_id"))==ingredientId)) throw new IllegalArgumentException();
            var item=Optional.ofNullable(db.one("SELECT name,base_unit FROM ingredient WHERE ingredient_id=?",ingredientId)).orElseThrow();
            return new Action(kind,"Add "+item.get("name")+" to grocery list #"+id+" · "+list.get("created_at"),
                id,quantity(args.path("quantity").asText())+" "+item.get("base_unit"),null,List.of());
        }
        var batch=kitchen.pantry(uid).stream().filter(r->number(r.get("pantry_item_id"))==id).findFirst().orElseThrow();
        String label=batch.get("ingredient")+" · "+batch.get("quantity")+" "+batch.get("base_unit")+" · expiry "+
            Objects.toString(batch.get("expiry_date"),"none");
        if ("use".equals(kind)) {
            fields(args,"kind","id","quantity");
            var amount=quantity(args.path("quantity").asText());
            if (amount.compareTo(new BigDecimal(batch.get("quantity").toString()))>0 || "expired".equals(batch.get("status")))
                throw new IllegalArgumentException();
            return new Action(kind,"Use from "+label,id,amount+" "+batch.get("base_unit"),null,List.of());
        }
        if (!"expiry".equals(kind)) throw new IllegalArgumentException();
        fields(args,"kind","id","expiry");
        return new Action(kind,"Update expiry for "+label,id,"",date(args.path("expiry").asText()),List.of());
    }

    String encode(Object value) {
        try { return json.writeValueAsString(value); }
        catch (Exception ex) { throw new IllegalArgumentException(); }
    }

    JsonNode decode(String value) {
        try { return json.readTree(value); }
        catch (Exception ex) { throw new IllegalArgumentException(); }
    }

    void offer(int uid,Map<String,Object> data) {
        boolean plan=data.containsKey("plan");
        if (!plan && !data.containsKey("action")) return;
        if (plan && data.containsKey("action")) throw new IllegalArgumentException();
        if (plan && ((Planner.Plan)data.get("plan")).overBudget()) return;
        String id=UUID.randomUUID().toString();
        String kind=plan?"plan":"action";
        db.update("""
            INSERT INTO ai_proposal(proposal_id,user_id,payload,preview,expires_at)
            VALUES(?,?,?,?,NOW()+INTERVAL 15 MINUTE)
            """,id,uid,encode(Map.of(kind,data.get(kind+"Input"))),encode(data.get(kind)));
        data.put("proposalId",id);
    }

    private ResponseStatusException conflict() { return new ResponseStatusException(HttpStatus.CONFLICT); }

    @Transactional(isolation=Isolation.SERIALIZABLE)
    public Map<String,Object> decide(int uid,String id,boolean confirm) {
        var row=db.one("""
            SELECT payload,preview FROM ai_proposal WHERE user_id=? AND proposal_id=?
            AND status='pending' AND expires_at>NOW() FOR UPDATE
            """,uid,id);
        if (row==null) throw conflict();
        Map<String,Object> result=new LinkedHashMap<>();
        if (confirm) {
            var payload=decode(row.get("payload").toString());
            boolean planning=payload.has("plan");
            var args=payload.get(planning?"plan":"action");
            Object current=planning?planner.generate(uid,args):action(uid,args);
            if (!decode(encode(current)).equals(decode(row.get("preview").toString()))) throw conflict();
            if (current instanceof Planner.Plan plan) save(uid,plan,result);
            else execute(uid,(Action)current,args);
        }
        String status=confirm?"confirmed":"cancelled";
        if (db.update("UPDATE ai_proposal SET status=? WHERE user_id=? AND proposal_id=? AND status='pending' AND expires_at>NOW()",
                status,uid,id)!=1) throw conflict();
        result.put("status",status);
        return result;
    }

    private void save(int uid,Planner.Plan plan,Map<String,Object> result) {
        for (var old:plan.remove()) kitchen.removeMeal(uid,old.planId());
        for (var meal:plan.meals()) if(meal.planId()==0) {
            kitchen.addMeal(uid,Map.of("recipe_id",""+meal.recipeId(),"servings",""+meal.servings(),
                "plan_date",meal.date().toString(),"meal_type",meal.type()));
        }
        if (plan.createList() && !plan.shopping().isEmpty()) {
            int list=kitchen.newList(uid);
            for(var item:plan.shopping()) kitchen.addListItem(uid,list,item.ingredientId(),item.quantity());
            result.put("listId",list);
        }
    }

    private void execute(int uid,Action action,JsonNode args) {
        switch(action.kind) {
            case "add" -> kitchen.addBatch(uid,Map.of("ingredient_id",""+action.id,"quantity",args.path("quantity").asText(),
                "expiry_date",Objects.toString(action.expiry,"")));
            case "list_add" -> kitchen.addListItem(uid,action.id,integer(args,"ingredientId",Integer.MAX_VALUE),
                quantity(args.path("quantity").asText()));
            case "use" -> kitchen.useBatch(uid,action.id,quantity(args.path("quantity").asText()));
            case "expiry" -> kitchen.changeExpiry(uid,action.id,action.expiry);
            case "cook" -> {
                var row=Optional.ofNullable(db.one("SELECT recipe_id,servings FROM meal_plan WHERE user_id=? AND plan_id=? FOR UPDATE",
                    uid,action.id)).orElseThrow();
                db.callInt("{call sp_cook_confirmed(?,?,?,?,?,?)}",uid,row.get("recipe_id"),row.get("servings"),
                    args.path("allowSwaps").asBoolean(),action.id);
            }
            default -> throw conflict();
        }
    }
}
