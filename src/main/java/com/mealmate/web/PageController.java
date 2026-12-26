package com.mealmate.web;

import com.mealmate.config.MealPrincipal;
import com.mealmate.service.*;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.dao.DataAccessException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import jakarta.servlet.http.*;
import java.math.BigDecimal;
import java.time.*;
import java.time.temporal.TemporalAdjusters;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.*;
import static com.mealmate.service.Inputs.*;

@Controller
public class PageController {
    private final KitchenService kitchen; private final Accounts accounts;
    public PageController(KitchenService kitchen,Accounts accounts){this.kitchen=kitchen;this.accounts=accounts;}
    private static int uid(MealPrincipal p){return p.account().id();}
    private static String page(Model m,String view,String title,String sub){m.addAttribute("page",view);m.addAttribute("title",title);m.addAttribute("subtitle",sub);m.addAttribute("active",view.equals("recipe")||view.equals("recipe-new")?"/recipes":"/"+view);return "layout";}
    private static String go(String path,RedirectAttributes flash,String msg){flash.addFlashAttribute("message",msg);flash.addFlashAttribute("messageType","ok");return "redirect:"+path;}
    private static String fail(String path,RedirectAttributes flash,Exception e){flash.addFlashAttribute("message",error(e));flash.addFlashAttribute("messageType","err");return "redirect:"+path;}
    public static String error(Exception e){if(e instanceof IllegalArgumentException||e instanceof NoSuchElementException)return e.getMessage();if(e instanceof org.springframework.dao.DuplicateKeyException)return "That value or meal slot already exists.";return "The operation could not be completed. Check the supplied details and available stock.";}
    private void catalogue(Model m){m.addAttribute("ingredients",kitchen.ingredients());}
    @GetMapping("/") String home(@AuthenticationPrincipal MealPrincipal p){return p!=null?"redirect:/pantry":"redirect:/login";}
    @GetMapping("/login") String login(@AuthenticationPrincipal MealPrincipal p,Model m){if(p!=null)return "redirect:/pantry";return page(m,"login","Sign in","Welcome to Pantry Planner.");}
    @PostMapping("/register") String register(@RequestParam Map<String,String> p,RedirectAttributes flash,HttpServletRequest request,HttpServletResponse response){
        try{
            var user=accounts.register(p.get("name"),p.get("email"),p.get("password"),p.get("goal"));
            var principal=new MealPrincipal(user);
            request.getSession(true);request.changeSessionId();
            var ctx=SecurityContextHolder.createEmptyContext();ctx.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(principal,null,principal.getAuthorities()));
            SecurityContextHolder.setContext(ctx);
            new HttpSessionSecurityContextRepository().saveContext(ctx,request,response);
            return go("/pantry",flash,"Welcome, "+user.name()+"! Your account is ready.");
        }catch(IllegalArgumentException|DataAccessException e){return fail("/login",flash,e);}
    }
    @GetMapping("/pantry") String pantry(@AuthenticationPrincipal MealPrincipal p,Model m){
        var rows=kitchen.pantry(uid(p));var soon=rows.stream().filter(r->"expiring soon".equals(r.get("status"))).toList();var ready=kitchen.recipes(uid(p),null,null,false,true);
        m.addAttribute("rows",rows);m.addAttribute("soonRows",soon);m.addAttribute("cookable",ready);
        m.addAttribute("expired",rows.stream().filter(r->"expired".equals(r.get("status"))).count());
        m.addAttribute("distinct",rows.stream().map(r->r.get("ingredient_id")).distinct().count());
        var counts=new LinkedHashMap<String,Long>();for(String s:List.of("all","expiring soon","expired","fresh","no expiry"))counts.put(s,s.equals("all")?(long)rows.size():rows.stream().filter(x->s.equals(x.get("status"))).count());m.addAttribute("counts",counts);
        catalogue(m);return page(m,"pantry","My pantry","Hi "+p.account().name().split(" ")[0]+", here is everything in your kitchen.");
    }
    @PostMapping("/pantry") String pantryAction(@AuthenticationPrincipal MealPrincipal u,@RequestParam Map<String,String> p,RedirectAttributes f){
        try{int id=uid(u);String msg=switch(p.getOrDefault("action","")){
            case "add"->{kitchen.addBatch(id,p);yield "Added a new batch to your pantry.";}
            case "use"->{kitchen.useBatch(id,Inputs.id(p.get("pantry_item_id")),quantity(p.get("quantity")));yield "Pantry updated.";}
            case "expiry"->{kitchen.changeExpiry(id,Inputs.id(p.get("pantry_item_id")),optionalDate(p.get("expiry_date")));yield "Expiry date saved.";}
            case "discard_expired"->kitchen.discard(id)+" expired batch(es) removed.";
            default->throw new IllegalArgumentException("Unknown action.");};
            return go("/pantry",f,msg);
        }catch(IllegalArgumentException|DataAccessException|NoSuchElementException e){return fail("/pantry",f,e);}
    }
    @GetMapping("/recipes") String recipes(@AuthenticationPrincipal MealPrincipal p,@RequestParam(required=false) String q,@RequestParam(name="ingredient_id",required=false) Integer ing,@RequestParam(name="within_goal",required=false) String goal,@RequestParam(name="can_cook",required=false) String cook,Model m){
        var rows=kitchen.recipes(uid(p),q,ing,yes(goal),yes(cook));m.addAttribute("rows",rows);m.addAttribute("search",q==null?"":q);m.addAttribute("selectedIngredient",ing);m.addAttribute("withinGoal",yes(goal));m.addAttribute("cookOnly",yes(cook));catalogue(m);
        return page(m,"recipes","Recipes",rows.size()+" recipes · "+rows.stream().filter(r->yes(r.get("can_cook"))).count()+" ready to cook");
    }
    @PostMapping("/recipes") String deactivate(@AuthenticationPrincipal MealPrincipal p,@RequestParam("recipe_id") int rid,RedirectAttributes f){
        try{kitchen.deactivate(p.account(),rid);return go("/recipes",f,"Recipe removed from the shared catalogue.");}catch(IllegalArgumentException|DataAccessException|NoSuchElementException e){return fail("/recipes",f,e);}
    }
    @GetMapping("/recipe") String recipe(@AuthenticationPrincipal MealPrincipal p,@RequestParam int id,@RequestParam(required=false) Integer servings,Model m){
        var data=kitchen.recipe(uid(p),id,servings);m.addAllAttributes(data);
        @SuppressWarnings("unchecked") var r=(Map<String,Object>)data.get("recipe");
        @SuppressWarnings("unchecked") var needs=(List<Map<String,Object>>)data.get("ingredients");
        m.addAttribute("missingCount",needs.stream().filter(x->decimal(x.get("missing"))>0).count());
        return page(m,"recipe",r.get("title").toString(),needs.size()+" ingredients · base recipe serves "+r.get("servings"));
    }
    @PostMapping("/recipe") String recipeAction(@AuthenticationPrincipal MealPrincipal u,@RequestParam Map<String,String> p,RedirectAttributes f){
        int rid=0,sv=1;
        try{rid=id(p.get("recipe_id"));sv=range(p.get("servings"),1,100);
            if("cook".equals(p.get("do"))){var swaps=kitchen.cook(uid(u),rid,sv,yes(p.get("use_subst")));return go("/pantry",f,"Cooked! Ingredients deducted, soonest-expiring first. Substitutions: "+swaps);}
            var lid=kitchen.recipeList(uid(u),rid,sv);if(lid!=null)return go("/lists?id="+lid,f,"Grocery list created with missing items.");
            return go("/recipe?id="+rid+"&servings="+sv,f,"You already have everything. No list needed.");
        }catch(IllegalArgumentException|DataAccessException|NoSuchElementException e){return fail(rid>0?"/recipe?id="+rid+"&servings="+sv:"/recipes",f,e);}
    }
    @GetMapping("/recipe-new") String newRecipe(Model m){catalogue(m);return page(m,"recipe-new","New recipe","Saved as one transaction: the recipe and all its ingredients, or nothing.");}
    @PostMapping("/recipe-new") String newRecipeAction(@RequestParam Map<String,String> p,@RequestParam(name="ing[]") List<String> ings,@RequestParam(name="qty[]") List<String> quantities,RedirectAttributes f){
        try{var ids=new ArrayList<Integer>();var q=new ArrayList<BigDecimal>();if(ings.size()!=quantities.size()||ings.size()>30)throw new IllegalArgumentException("Check ingredient rows.");
            for(int i=0;i<ings.size();i++){if(ings.get(i).isBlank()&&quantities.get(i).isBlank())continue;ids.add(id(ings.get(i)));q.add(quantity(quantities.get(i)));}
            int rid=kitchen.createRecipe(p.get("title"),p.get("instructions"),range(p.get("servings"),1,100),decimal(p.get("calories"),BigDecimal.ZERO,new BigDecimal("99999.99")),ids,q);
            return go("/recipe?id="+rid,f,"Recipe saved with "+ids.size()+" ingredients.");
        }catch(IllegalArgumentException|DataAccessException e){return fail("/recipe-new",f,e);}
    }
    @GetMapping("/ingredients") String ingredients(Model m){var rows=kitchen.ingredients();m.addAttribute("rows",rows);m.addAttribute("swaps",kitchen.substitutes().stream().collect(Collectors.groupingBy(x->number(x.get("ingredient_id")))));m.addAttribute("unused",rows.stream().filter(x->number(x.get("recipes"))==0).count());return page(m,"ingredients","Ingredients",rows.size()+" ingredients · shared catalogue");}
    @PostMapping("/ingredients") String addIngredient(@RequestParam Map<String,String> p,RedirectAttributes f){try{kitchen.addIngredient(p);return go("/ingredients",f,"Ingredient added.");}catch(IllegalArgumentException|DataAccessException e){return fail("/ingredients",f,e);}}
    @GetMapping("/use-first") String rescue(@AuthenticationPrincipal MealPrincipal u,@RequestParam(defaultValue="5") int days,Model m){days=Math.max(1,Math.min(days,30));m.addAttribute("days",days);m.addAttribute("windows",List.of(2,3,5,7,14));m.addAttribute("rows",kitchen.rescue(uid(u),days));m.addAttribute("expiring",kitchen.expiring(uid(u),days));return page(m,"use-first","Use it before you lose it","Recipes you can cook now, ranked by how much of your soon-to-expire food they save.");}
    private record Window(boolean daily,LocalDate day,int offset,LocalDate from,LocalDate to){String url(){return "/week?"+(daily?"view=day&date="+day:"view=week&w="+offset);}}
    private static Window window(String view,String date,String w){boolean daily="day".equals(view);LocalDate day=date==null||date.isBlank()?LocalDate.now():Inputs.date(date);int offset=w==null||w.isBlank()?0:range(w,-52,52);var from=daily?day:LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).plusWeeks(offset);return new Window(daily,day,offset,from,daily?from:from.plusDays(6));}
    public record DayView(LocalDate date,String label,String shortDate,List<Map<String,Object>> meals,double calories){ public boolean hasMeal(String type){return meals.stream().anyMatch(x->type.equals(x.get("meal_type")));} }
    @GetMapping("/week") String week(@AuthenticationPrincipal MealPrincipal u,@RequestParam(required=false) String view,@RequestParam(required=false) String date,@RequestParam(required=false) String w,Model m){
        var v=window(view,date,w);var meals=kitchen.plan(uid(u),v.from(),v.to());var cals=kitchen.calories(uid(u),v.from(),v.to());
        var days=v.from().datesUntil(v.to().plusDays(1)).map(d->new DayView(d,d.format(DateTimeFormatter.ofPattern("EEE",Locale.ENGLISH)),d.format(DateTimeFormatter.ofPattern("d MMM",Locale.ENGLISH)),meals.stream().filter(x->d.toString().equals(x.get("plan_date").toString())).toList(),cals.stream().filter(x->d.toString().equals(x.get("plan_date").toString())).mapToDouble(x->decimal(x.get("planned_kcal"))).sum())).toList();
        m.addAttribute("daily",v.daily());m.addAttribute("day",v.day());m.addAttribute("offset",v.offset());m.addAttribute("days",days);m.addAttribute("mealTypes",List.of("breakfast","lunch","dinner","snack"));m.addAttribute("recipes",kitchen.recipes(uid(u),null,null,false,false));m.addAttribute("total",meals.size());m.addAttribute("uncooked",meals.stream().filter(x->!yes(x.get("is_cooked"))).count());m.addAttribute("totalKcal",Math.round(days.stream().mapToDouble(DayView::calories).sum()));m.addAttribute("prevDay",v.day().minusDays(1));m.addAttribute("nextDay",v.day().plusDays(1));
        return page(m,"week",v.daily()?v.day().format(DateTimeFormatter.ofPattern("EEEE",Locale.ENGLISH)):"Weekly meal plan",v.from()+" – "+v.to()+" · goal "+u.account().goal()+" kcal/day");
    }
    @PostMapping("/week") String weekAction(@AuthenticationPrincipal MealPrincipal u,@RequestParam Map<String,String> p,RedirectAttributes f){
        String back="/week";try{var v=window(p.get("view"),p.get("date"),p.get("w"));back=v.url();switch(p.getOrDefault("action","")){
            case "add": kitchen.addMeal(uid(u),p);return go(back,f,"Meal added to your plan.");
            case "remove": kitchen.removeMeal(uid(u),id(p.get("plan_id")));return go(back,f,"Meal removed.");
            case "cook": kitchen.cookMeal(uid(u),id(p.get("plan_id")));return go(back,f,"Cooked! Ingredients were deducted.");
            case "list": var lid=kitchen.weekList(uid(u),v.from(),v.to());return lid==null?go(back,f,"Your pantry already covers these planned meals."):go("/lists?id="+lid,f,"Grocery list created.");
            default:throw new IllegalArgumentException("Unknown action.");
        }}catch(IllegalArgumentException|NoSuchElementException|DataAccessException e){return fail(back,f,e);}
    }
    @GetMapping("/lists") String lists(@AuthenticationPrincipal MealPrincipal u,@RequestParam(required=false) Integer id,Model m){
        var history=kitchen.lists(uid(u));m.addAttribute("history",history);Integer lid=id!=null?id:history.isEmpty()?null:number(history.getFirst().get("grocery_list_id"));m.addAttribute("lid",lid);if(lid!=null){var list=kitchen.list(uid(u),lid);var items=kitchen.items(uid(u),lid);m.addAttribute("list",list);m.addAttribute("items",items);m.addAttribute("bought",items.stream().filter(x->yes(x.get("purchased"))).count());m.addAllAttributes(kitchen.compare(uid(u),lid));catalogue(m);}return page(m,"lists","Grocery lists",history.size()+" lists · "+history.stream().mapToInt(x->number(x.get("to_buy"))).sum()+" items still to buy");
    }
    @PostMapping("/lists") String listsAction(@AuthenticationPrincipal MealPrincipal u,@RequestParam Map<String,String> p,RedirectAttributes f){
        int lid=0;try{int uid=uid(u);var act=p.getOrDefault("action","");if(act.equals("new"))return go("/lists?id="+kitchen.newList(uid),f,"Empty list created.");
            lid=id(p.get("list_id"));switch(act){
            case "buy"->kitchen.buy(uid,lid,id(p.get("ingredient_id")),optionalDate(p.get("expiry_date")));
            case "add"->kitchen.addListItem(uid,lid,id(p.get("ingredient_id")),quantity(p.get("quantity")));
            case "remove"->kitchen.removeListItem(uid,lid,id(p.get("ingredient_id")));
            case "archive"->kitchen.archive(uid,lid);
            default->throw new IllegalArgumentException("Unknown action.");
            }return go("/lists?id="+lid,f,switch(act){case "buy"->"Item bought and added to your pantry.";case "archive"->"List archived.";case "remove"->"Item removed.";default->"Item added.";});
        }catch(IllegalArgumentException|NoSuchElementException|DataAccessException e){return fail("/lists",f,e);}
    }
    @GetMapping("/stores") String stores(@RequestParam(required=false) Integer store,Model m){var stores=kitchen.stores();Integer sid=store!=null?store:stores.isEmpty()?null:number(stores.getFirst().get("store_id"));m.addAttribute("stores",stores);m.addAttribute("sid",sid);m.addAttribute("prices",sid==null?List.of():kitchen.prices(sid));return page(m,"stores","Stores & prices",stores.size()+" stores · price per pack in USD · sample or administrator-entered prices");}
    @PostMapping("/stores") String setPrice(@AuthenticationPrincipal MealPrincipal u,@RequestParam Map<String,String> p,RedirectAttributes f){try{kitchen.setPrice(u.account(),p);return go("/stores?store="+id(p.get("store_id")),f,"Price saved.");}catch(IllegalArgumentException|DataAccessException e){return fail("/stores",f,e);}}
    @GetMapping("/waste") String waste(@AuthenticationPrincipal MealPrincipal u,Model m){
        var w=kitchen.waste(uid(u));m.addAllAttributes(w);
        @SuppressWarnings("unchecked") var monthly=(List<Map<String,Object>>)w.get("months");
        var months=new LinkedHashMap<String,Integer>();
        for(int i=5;i>=0;i--){var ym=YearMonth.now().minusMonths(i);months.put(ym.getMonth().getDisplayName(java.time.format.TextStyle.SHORT,Locale.ENGLISH),monthly.stream().filter(r->ym.toString().equals(r.get("month"))).mapToInt(r->number(r.get("batches_wasted"))).sum());}
        m.addAttribute("chart",months);m.addAttribute("maxMonth",Math.max(1,months.values().stream().mapToInt(x->x).max().orElse(1)));return page(m,"waste","Waste insights","Every expired batch you discard is logged automatically by a database trigger.");
    }
    @GetMapping("/admin") String admin(Model m){var users=accounts.adminUsers();m.addAttribute("users",users);m.addAttribute("log",accounts.loginLog());return page(m,"admin","Administration",users.size()+" accounts · last 15 sign-in attempts");}
    @GetMapping("/security-demo") String securityDemo(Model m){return page(m,"security-demo","SQL injection demo","A safe simulation with fictional data; no vulnerable query is executed.");}
    @ExceptionHandler({NoSuchElementException.class,IllegalArgumentException.class})
    @ResponseStatus(org.springframework.http.HttpStatus.BAD_REQUEST)
    String invalid(Exception e,Model m){m.addAttribute("problem",error(e));return page(m,"problem","Unable to open this page","");}
    @ExceptionHandler(DataAccessException.class)
    @ResponseStatus(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE)
    String database(DataAccessException e,Model m){m.addAttribute("problem","Database operation unavailable. Verify configuration and database availability.");return page(m,"problem","Unable to open this page","");}
}
