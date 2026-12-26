package com.mealmate.repository;

import java.time.LocalDate;
import java.math.BigDecimal;
import java.util.*;
import org.springframework.stereotype.Repository;
import static com.mealmate.service.Inputs.*;

@Repository
public class KitchenRepository {
    private final Db db;
    public KitchenRepository(Db db){this.db=db;}
    public List<Map<String,Object>> pantry(int uid){return db.rows("SELECT * FROM v_user_pantry WHERE user_id=? ORDER BY FIELD(status,'expired','expiring soon','fresh','no expiry'),days_left,ingredient",uid);}
    public List<Map<String,Object>> expiring(int uid,int days){return db.rows("SELECT p.pantry_item_id,p.ingredient_id,i.name,p.quantity,i.base_unit,p.expiry_date,DATEDIFF(p.expiry_date,CURDATE()) AS d FROM pantry_item p JOIN ingredient i ON i.ingredient_id=p.ingredient_id WHERE p.user_id=? AND p.expiry_date BETWEEN CURDATE() AND DATE_ADD(CURDATE(),INTERVAL ? DAY) ORDER BY p.expiry_date,i.name",uid,days);}
    public int addBatch(int uid,int ing,BigDecimal qty,LocalDate expiry){return db.insert("INSERT INTO pantry_item(user_id,ingredient_id,quantity,expiry_date) VALUES(?,?,?,?)",uid,ing,qty,expiry);}
    public Map<String,Object> lockBatch(int uid,int id){return db.one("SELECT quantity,expiry_date FROM pantry_item WHERE user_id=? AND pantry_item_id=? FOR UPDATE",uid,id);}
    public void deleteBatch(int uid,int id){db.update("DELETE FROM pantry_item WHERE user_id=? AND pantry_item_id=?",uid,id);}
    public void reduceBatch(int uid,int id,BigDecimal qty){db.update("UPDATE pantry_item SET quantity=quantity-? WHERE user_id=? AND pantry_item_id=?",qty,uid,id);}
    public int expiry(int uid,int id,LocalDate expiry){return db.update("UPDATE pantry_item SET expiry_date=? WHERE user_id=? AND pantry_item_id=?",expiry,uid,id);}
    public int discard(int uid){return db.update("DELETE FROM pantry_item WHERE user_id=? AND expiry_date<CURDATE()",uid);}
    public List<Map<String,Object>> ingredients(){return db.rows("SELECT i.ingredient_id,i.name,i.base_unit,COUNT(r.recipe_id) AS recipes FROM ingredient i LEFT JOIN recipe_ingredient ri ON ri.ingredient_id=i.ingredient_id LEFT JOIN recipe r ON r.recipe_id=ri.recipe_id AND r.is_active GROUP BY i.ingredient_id,i.name,i.base_unit ORDER BY i.name");}
    public List<Map<String,Object>> allSubstitutes(){return db.rows("SELECT s.ingredient_id,s.substitute_id,i.name,i.base_unit,s.ratio FROM substitute s JOIN ingredient i ON i.ingredient_id=s.substitute_id ORDER BY i.name");}
    public int addIngredient(String name,String unit){return db.insert("INSERT INTO ingredient(name,base_unit) VALUES(?,?)",name,unit);}
    public List<Map<String,Object>> recipes(int uid,String search,Integer ing,boolean goal,boolean cook){
        var sql=new StringBuilder("SELECT s.*,fn_can_cook(?,s.recipe_id,s.servings) AS can_cook FROM v_recipe_summary s WHERE 1=1");
        List<Object> p=new ArrayList<>();p.add(uid);
        if(search!=null&&!search.isBlank()){sql.append(" AND s.title LIKE ?");p.add(search+"%");}
        if(ing!=null){sql.append(" AND s.recipe_id IN (SELECT recipe_id FROM recipe_ingredient WHERE ingredient_id=?)");p.add(ing);}
        if(goal){sql.append(" AND s.calories_per_serving <= (SELECT daily_calorie_goal FROM user WHERE user_id=?)");p.add(uid);}
        sql.append(" ORDER BY s.title");
        var result=db.rows(sql.toString(),p.toArray());
        return cook?result.stream().filter(r->yes(r.get("can_cook"))).toList():result;
    }
    public Map<String,Object> recipe(int id){return db.one("SELECT * FROM recipe WHERE recipe_id=? AND is_active",id);}
    public List<Map<String,Object>> requirements(int uid,int rid,int servings){return db.rows("SELECT i.ingredient_id,i.name,i.base_unit,ri.required_quantity AS base_need,ROUND(ri.required_quantity * ? / r.servings,2) AS required_quantity,fn_usable_stock(?,ri.ingredient_id) AS have,fn_missing_qty(?,r.recipe_id,ri.ingredient_id,?) AS missing FROM recipe r JOIN recipe_ingredient ri ON ri.recipe_id=r.recipe_id JOIN ingredient i ON i.ingredient_id=ri.ingredient_id WHERE r.recipe_id=? ORDER BY missing DESC,i.name",servings,uid,uid,servings,rid);}
    public List<Map<String,Object>> recipeSubstitutes(int uid,int rid){return db.rows("SELECT i.name AS ingredient,j.name AS substitute,j.base_unit,s.ratio,fn_usable_stock(?,j.ingredient_id) AS available FROM recipe_ingredient ri JOIN substitute s ON s.ingredient_id=ri.ingredient_id JOIN ingredient i ON i.ingredient_id=s.ingredient_id JOIN ingredient j ON j.ingredient_id=s.substitute_id WHERE ri.recipe_id=?",uid,rid);}
    public boolean canSubstitute(int uid,int rid,int servings){return yes(db.one("SELECT fn_can_cook_subst(?,?,?) AS feasible",uid,rid,servings).get("feasible"));}
    public int insertRecipe(String title,String instructions,int servings,BigDecimal calories){return db.insert("INSERT INTO recipe(title,instructions,servings,calories_per_serving) VALUES(?,?,?,?)",title,instructions,servings,calories);}
    public void addRecipeIngredient(int rid,int ing,BigDecimal qty){db.update("INSERT INTO recipe_ingredient(recipe_id,ingredient_id,required_quantity) VALUES(?,?,?)",rid,ing,qty);}
    public int deactivate(int rid){return db.update("UPDATE recipe SET is_active=FALSE WHERE recipe_id=? AND is_active",rid);}
    public Integer cook(int uid,int rid,int servings,boolean substitutes,Integer plan){return db.callInt("{call sp_cook_recipe(?,?,?,?,?,?)}",uid,rid,servings,substitutes,plan);}
    public List<Map<String,Object>> recipeMissing(int uid,int rid,int servings){return requirements(uid,rid,servings).stream().filter(r->decimal(r.get("missing"))>0).toList();}
    public List<Map<String,Object>> rescue(int uid,int days){return db.rows("CALL sp_use_it_first(?,?)",uid,days);}
    public List<Map<String,Object>> plan(int uid,LocalDate from,LocalDate to){return db.rows("SELECT mp.*,r.title,r.is_active,r.calories_per_serving,fn_can_cook_subst(mp.user_id,mp.recipe_id,mp.servings) AS can_cook FROM meal_plan mp JOIN recipe r ON r.recipe_id=mp.recipe_id WHERE mp.user_id=? AND mp.plan_date BETWEEN ? AND ? ORDER BY mp.plan_date,FIELD(mp.meal_type,'breakfast','lunch','dinner','snack')",uid,from,to);}
    public List<Map<String,Object>> calories(int uid,LocalDate from,LocalDate to){return db.rows("SELECT plan_date,planned_kcal FROM v_plan_day_calories WHERE user_id=? AND plan_date BETWEEN ? AND ?",uid,from,to);}
    public int addMeal(int uid,LocalDate date,String type,int rid,int servings){return db.insert("INSERT INTO meal_plan(user_id,plan_date,meal_type,recipe_id,servings) VALUES(?,?,?,?,?)",uid,date,type,rid,servings);}
    public int removeMeal(int uid,int id){return db.update("DELETE FROM meal_plan WHERE user_id=? AND plan_id=?",uid,id);}
    public Map<String,Object> planMeal(int uid,int id){return db.one("SELECT recipe_id,servings,is_cooked FROM meal_plan WHERE user_id=? AND plan_id=?",uid,id);}
    public List<Map<String,Object>> weekMissing(int uid,LocalDate from,LocalDate to){
        var inventory=new com.mealmate.planning.Inventory(pantry(uid),List.of());
        var rows=db.rows("""
            SELECT mp.plan_date,mp.servings,r.servings base_servings,ri.ingredient_id,
              ri.required_quantity,i.name,i.base_unit
            FROM meal_plan mp JOIN recipe r USING(recipe_id)
            JOIN recipe_ingredient ri ON ri.recipe_id=r.recipe_id JOIN ingredient i USING(ingredient_id)
            WHERE mp.user_id=? AND mp.plan_date BETWEEN ? AND ? AND NOT mp.is_cooked
            ORDER BY mp.plan_date,mp.meal_type,ri.ingredient_id
            """,uid,from,to);
        for(var row:rows){
            LocalDate date=LocalDate.parse(row.get("plan_date").toString());
            inventory.allocate(date.isBefore(LocalDate.now()) ? LocalDate.now() : date,number(row.get("ingredient_id")),
                row.get("name").toString(),row.get("base_unit").toString(),(BigDecimal)row.get("required_quantity"),
                number(row.get("servings")),number(row.get("base_servings")),false);
        }
        return inventory.shopping().stream().map(x->Map.<String,Object>of("ingredient_id",x.ingredientId(),"missing",x.quantity())).toList();
    }
    public List<Map<String,Object>> lists(int uid){return db.rows("SELECT gl.grocery_list_id,gl.created_at,gl.is_active,COUNT(gli.ingredient_id) AS items,COALESCE(SUM(gli.purchased=FALSE),0) AS to_buy FROM grocery_list gl LEFT JOIN grocery_list_item gli ON gli.grocery_list_id=gl.grocery_list_id WHERE gl.user_id=? GROUP BY gl.grocery_list_id,gl.created_at,gl.is_active ORDER BY gl.created_at DESC,gl.grocery_list_id DESC",uid);}
    public Map<String,Object> list(int uid,int lid){return db.one("SELECT * FROM grocery_list WHERE user_id=? AND grocery_list_id=?",uid,lid);}
    public List<Map<String,Object>> listItems(int lid){return db.rows("SELECT gli.ingredient_id,i.name,i.base_unit,gli.quantity,gli.purchased FROM grocery_list_item gli JOIN ingredient i ON i.ingredient_id=gli.ingredient_id WHERE grocery_list_id=? ORDER BY purchased,i.name",lid);}
    public int newList(int uid){return db.insert("INSERT INTO grocery_list(user_id) VALUES(?)",uid);}
    public void buy(int lid,int ing,LocalDate expiry){db.update("CALL sp_mark_purchased(?,?,?)",lid,ing,expiry);}
    public void addListItem(int lid,int ing,BigDecimal qty){db.update("INSERT INTO grocery_list_item(grocery_list_id,ingredient_id,quantity) VALUES(?,?,?)",lid,ing,qty);}
    public int removeListItem(int uid,int lid,int ing){return db.update("DELETE gli FROM grocery_list_item gli JOIN grocery_list gl ON gl.grocery_list_id=gli.grocery_list_id WHERE gl.user_id=? AND gl.is_active AND gl.grocery_list_id=? AND gli.ingredient_id=? AND NOT gli.purchased",uid,lid,ing);}
    public void archive(int uid,int lid){db.update("UPDATE grocery_list SET is_active=FALSE WHERE user_id=? AND grocery_list_id=?",uid,lid);}
    public List<Map<String,Object>> byStore(int lid){return db.rows("CALL sp_list_cost_by_store(?)",lid);}
    public List<Map<String,Object>> split(int lid){return db.rows("CALL sp_list_best_split(?)",lid);}
    public List<Map<String,Object>> stores(){return db.rows("SELECT s.*,COUNT(sp.ingredient_id) AS items,COALESCE(SUM(sp.in_stock),0) AS in_stock FROM store s LEFT JOIN store_price sp ON sp.store_id=s.store_id GROUP BY s.store_id ORDER BY s.name");}
    public List<Map<String,Object>> prices(int sid){return db.rows("SELECT i.ingredient_id,i.name,i.base_unit,sp.pack_size,sp.price,sp.in_stock,sp.updated_on,sp.source,(SELECT MIN(x.price/x.pack_size) FROM store_price x WHERE x.ingredient_id=i.ingredient_id AND x.in_stock) AS best_unit FROM ingredient i JOIN store_price sp ON sp.ingredient_id=i.ingredient_id WHERE sp.store_id=? ORDER BY i.name",sid);}
    public void setPrice(int uid,int sid,int ing,BigDecimal pack,BigDecimal price,boolean inStock){db.update("CALL sp_set_price(?,?,?,?,?,?)",uid,sid,ing,pack,price,inStock);}
    public Map<String,Object> wasteTotals(int uid){return db.one("SELECT COUNT(*) AS n,COALESCE(SUM(wasted_on>=CURDATE()-INTERVAL 30 DAY),0) AS last30 FROM waste_log WHERE user_id=?",uid);}
    public int cooked(int uid){return number(db.one("SELECT COUNT(*) AS n FROM cook_log WHERE user_id=?",uid).get("n"));}
    public List<Map<String,Object>> wasteTop(int uid){return db.rows("SELECT ingredient,base_unit,batches_wasted,qty_wasted FROM v_waste_by_ingredient WHERE user_id=? ORDER BY batches_wasted DESC,qty_wasted DESC LIMIT 6",uid);}
    public List<Map<String,Object>> wasteMonth(int uid){return db.rows("SELECT month,batches_wasted FROM v_waste_monthly WHERE user_id=?",uid);}
    public List<Map<String,Object>> wasteRecent(int uid){return db.rows("SELECT w.wasted_on,w.quantity,w.expiry_date,i.name,i.base_unit FROM waste_log w JOIN ingredient i ON i.ingredient_id=w.ingredient_id WHERE w.user_id=? ORDER BY wasted_on DESC,waste_id DESC LIMIT 8",uid);}
}
