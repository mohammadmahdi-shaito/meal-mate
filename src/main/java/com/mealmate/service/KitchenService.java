package com.mealmate.service;
import com.mealmate.repository.KitchenRepository;
import java.time.*;
import java.math.BigDecimal;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.access.AccessDeniedException;
import static com.mealmate.service.Inputs.*;
@Service
public class KitchenService {
    private final KitchenRepository repo;
    public KitchenService(KitchenRepository repo){this.repo=repo;}
    public List<Map<String,Object>> pantry(int uid){return repo.pantry(uid);}
    public List<Map<String,Object>> expiring(int uid,int days){return repo.expiring(uid,days);}
    public int addBatch(int uid,Map<String,String> p){return repo.addBatch(uid,id(p.get("ingredient_id")),quantity(p.get("quantity")),optionalDate(p.get("expiry_date")));}
    @Transactional
    public void useBatch(int uid,int bid,BigDecimal qty){
        var r=owned(repo.lockBatch(uid,bid));
        if(r.get("expiry_date")!=null&&LocalDate.parse(r.get("expiry_date").toString()).isBefore(LocalDate.now()))throw new IllegalArgumentException("Discard expired batches instead of using them.");
        if(qty.compareTo(new BigDecimal(r.get("quantity").toString()))>=0)repo.deleteBatch(uid,bid);else repo.reduceBatch(uid,bid,qty);
    }
    public void changeExpiry(int uid,int bid,LocalDate d){if(repo.expiry(uid,bid,d)==0&&repo.pantry(uid).stream().noneMatch(x->number(x.get("pantry_item_id"))==bid))throw new NoSuchElementException("Batch not found.");}
    public int discard(int uid){return repo.discard(uid);}
    public List<Map<String,Object>> ingredients(){return repo.ingredients();}
    public List<Map<String,Object>> substitutes(){return repo.allSubstitutes();}
    public int addIngredient(Map<String,String> p){return repo.addIngredient(text(p.get("name"),100),choice(p.get("base_unit"),"g","ml","pcs"));}
    public List<Map<String,Object>> recipes(int uid,String search,Integer ing,boolean goal,boolean cook){if(search!=null&&search.length()>100)throw new IllegalArgumentException("Search is too long.");return repo.recipes(uid,search,ing,goal,cook);}
    public Map<String,Object> recipe(int uid,int rid,Integer servings){
        var r=owned(repo.recipe(rid));
        int sv=servings==null?number(r.get("servings")):servings;
        if(sv<1||sv>100)throw new IllegalArgumentException("Servings must be between 1 and 100.");
        var need=repo.requirements(uid,rid,sv);
        return Map.of("recipe",r,"servings",sv,"ingredients",need,"substitutes",repo.recipeSubstitutes(uid,rid),"canCook",need.stream().noneMatch(x->decimal(x.get("missing"))>0),"canCookWithSubstitutes",repo.canSubstitute(uid,rid,sv));
    }
    @Transactional
    public int createRecipe(String title,String instructions,int servings,BigDecimal calories,List<Integer> ingredients,List<BigDecimal> quantities){
        title=text(title,150);instructions=text(instructions,5000);
        if(servings<1||servings>100||calories.signum()<0||calories.compareTo(new BigDecimal("99999.99"))>0||ingredients.isEmpty()||ingredients.size()>30||ingredients.size()!=quantities.size()||new HashSet<>(ingredients).size()!=ingredients.size()||quantities.stream().anyMatch(x->x.signum()<=0))throw new IllegalArgumentException("Check recipe details and use unique positive ingredient quantities.");
        int id=repo.insertRecipe(title,instructions,servings,calories);
        for(int i=0;i<ingredients.size();i++)repo.addRecipeIngredient(id,ingredients.get(i),quantities.get(i));
        return id;
    }
    public void deactivate(UserAccount a,int rid){admin(a);if(repo.deactivate(rid)==0)throw new NoSuchElementException("Recipe not found.");}
    public Integer cook(int uid,int rid,int servings,boolean substitutions){if(servings<1||servings>100)throw new IllegalArgumentException("Invalid servings.");owned(repo.recipe(rid));return repo.cook(uid,rid,servings,substitutions,null);}
    @Transactional
    public Integer recipeList(int uid,int rid,int servings){if(servings<1||servings>100)throw new IllegalArgumentException("Invalid servings.");owned(repo.recipe(rid));return createMissingList(uid,repo.recipeMissing(uid,rid,servings));}
    public List<Map<String,Object>> rescue(int uid,int days){return repo.rescue(uid,days);}
    public List<Map<String,Object>> plan(int uid,LocalDate from,LocalDate to){validateDates(from,to);return repo.plan(uid,from,to);}
    public List<Map<String,Object>> calories(int uid,LocalDate from,LocalDate to){validateDates(from,to);return repo.calories(uid,from,to);}
    public int addMeal(int uid,Map<String,String> p){int rid=id(p.get("recipe_id"));owned(repo.recipe(rid));return repo.addMeal(uid,date(p.get("plan_date")),choice(p.get("meal_type"),"breakfast","lunch","dinner","snack"),rid,range(p.get("servings"),1,100));}
    public void removeMeal(int uid,int pid){if(repo.removeMeal(uid,pid)==0)throw new NoSuchElementException("Meal not found.");}
    public void cookMeal(int uid,int pid){var row=owned(repo.planMeal(uid,pid));if(yes(row.get("is_cooked")))throw new IllegalArgumentException("That meal is already cooked.");repo.cook(uid,number(row.get("recipe_id")),number(row.get("servings")),true,pid);}
    @Transactional
    public Integer weekList(int uid,LocalDate from,LocalDate to){validateDates(from,to);return createMissingList(uid,repo.weekMissing(uid,from,to));}
    private Integer createMissingList(int uid,List<Map<String,Object>> missing){
        if(missing.isEmpty())return null;
        int lid=repo.newList(uid);
        for(var row:missing)repo.addListItem(lid,number(row.get("ingredient_id")),new BigDecimal(row.get("missing").toString()));
        return lid;
    }
    public List<Map<String,Object>> lists(int uid){return repo.lists(uid);}
    public int newList(int uid){return repo.newList(uid);}
    public Map<String,Object> list(int uid,int lid){return owned(repo.list(uid,lid));}
    public List<Map<String,Object>> items(int uid,int lid){list(uid,lid);return repo.listItems(lid);}
    public void buy(int uid,int lid,int ing,LocalDate expiry){activeList(uid,lid);repo.buy(lid,ing,expiry);}
    public void addListItem(int uid,int lid,int ing,BigDecimal qty){activeList(uid,lid);repo.addListItem(lid,ing,qty);}
    public void removeListItem(int uid,int lid,int ing){activeList(uid,lid);if(repo.removeListItem(uid,lid,ing)==0)throw new NoSuchElementException("Unpurchased item not found.");}
    public void archive(int uid,int lid){activeList(uid,lid);repo.archive(uid,lid);}
    public Map<String,Object> compare(int uid,int lid){
        list(uid,lid);var items=repo.listItems(lid);var by=repo.byStore(lid);var split=repo.split(lid);
        double subtotal=split.stream().mapToDouble(x->decimal(x.get("cost"))).sum();
        var shopNames=split.stream().map(x->x.get("store_name")).distinct().toList();
        double delivery=repo.stores().stream().filter(x->shopNames.contains(x.get("name"))).mapToDouble(x->decimal(x.get("delivery_fee"))).sum();
        long open=items.stream().filter(x->!yes(x.get("purchased"))).count();
        return Map.of("byStore",by,"split",split,"splitSubtotal",subtotal,"splitDelivery",delivery,"splitTotal",subtotal+delivery,"splitComplete",split.size()==open,"openCount",open);
    }
    public List<Map<String,Object>> stores(){return repo.stores();}
    public List<Map<String,Object>> prices(int sid){return repo.prices(sid);}
    public void setPrice(UserAccount a,Map<String,String> p){admin(a);repo.setPrice(a.id(),id(p.get("store_id")),id(p.get("ingredient_id")),quantity(p.get("pack_size")),decimal(p.get("price"),BigDecimal.ZERO,new BigDecimal("99999999.99")),yes(p.get("in_stock")));}
    public Map<String,Object> waste(int uid){return Map.of("totals",repo.wasteTotals(uid),"cooked",repo.cooked(uid),"top",repo.wasteTop(uid),"months",repo.wasteMonth(uid),"recent",repo.wasteRecent(uid),"soon",repo.expiring(uid,3).size());}
    private void activeList(int uid,int id){if(!yes(list(uid,id).get("is_active")))throw new IllegalArgumentException("This list is archived.");}
    private static <T> T owned(T x){if(x==null)throw new NoSuchElementException("Resource not found.");return x;}
    private static void validateDates(LocalDate from,LocalDate to){if(from==null||to==null||to.isBefore(from)||java.time.temporal.ChronoUnit.DAYS.between(from,to)>31)throw new IllegalArgumentException("Choose a valid date range of at most 32 days.");}
    private static void admin(UserAccount a){if(!a.admin())throw new AccessDeniedException("Administrator only.");}
}
