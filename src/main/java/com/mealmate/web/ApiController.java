package com.mealmate.web;

import com.mealmate.config.MealPrincipal;
import com.mealmate.service.KitchenService;
import java.time.LocalDate;
import java.math.BigDecimal;
import java.util.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.*;
import static com.mealmate.service.Inputs.*;

@RestController
@RequestMapping("/api")
public class ApiController {
    private final KitchenService kitchen;
    public ApiController(KitchenService kitchen){this.kitchen=kitchen;}
    public record Result<T>(T data){}
    public record ApiError(String error){}
    public record Batch(@Positive int ingredientId,@NotNull @DecimalMin("0.01") @DecimalMax("99999999.99") BigDecimal quantity,LocalDate expiryDate){}
    public record Meal(@NotNull LocalDate date,@NotBlank String mealType,@Positive int recipeId,@Min(1) @Max(100) int servings){}
    public record RecipeRequest(@Positive int recipeId,@Min(1) @Max(100) int servings){}
    public record DateRange(@NotNull LocalDate from,@NotNull LocalDate to){}
    public record ListItem(@Positive int ingredientId,@NotNull @DecimalMin("0.01") @DecimalMax("99999999.99") BigDecimal quantity){}
    public record Purchase(@Positive int ingredientId,LocalDate expiryDate){}
    private static int uid(MealPrincipal p){return p.account().id();}
    private static <T> Result<T> ok(T t){return new Result<>(t);}
    @GetMapping("/csrf") Result<Map<String,String>> csrf(CsrfToken token){return ok(Map.of("headerName",token.getHeaderName(),"token",token.getToken(),"parameterName",token.getParameterName()));}
    @GetMapping("/pantry") Result<?> pantry(@AuthenticationPrincipal MealPrincipal p){return ok(kitchen.pantry(uid(p)));}
    @GetMapping("/pantry/expiring") Result<?> expiring(@AuthenticationPrincipal MealPrincipal p,@RequestParam(defaultValue="5") int days){if(days<1||days>30)throw new IllegalArgumentException("days must be 1–30.");return ok(kitchen.expiring(uid(p),days));}
    @PostMapping("/pantry") @ResponseStatus(HttpStatus.CREATED) Result<?> batch(@AuthenticationPrincipal MealPrincipal p,@Valid @RequestBody Batch batch){var input=new HashMap<String,String>();input.put("ingredient_id",String.valueOf(batch.ingredientId()));input.put("quantity",batch.quantity().toPlainString());if(batch.expiryDate()!=null)input.put("expiry_date",batch.expiryDate().toString());return ok(Map.of("pantryItemId",kitchen.addBatch(uid(p),input)));}
    @GetMapping("/ingredients") Result<?> ingredients(){return ok(kitchen.ingredients());}
    @GetMapping("/substitutes") Result<?> substitutions(){return ok(kitchen.substitutes());}
    @GetMapping("/recipes") Result<?> recipes(@AuthenticationPrincipal MealPrincipal p,@RequestParam(required=false) String q,@RequestParam(required=false) Integer ingredientId,@RequestParam(defaultValue="false") boolean withinGoal,@RequestParam(defaultValue="false") boolean cookable){return ok(kitchen.recipes(uid(p),q,ingredientId,withinGoal,cookable));}
    @GetMapping("/recipes/{id}") Result<?> recipe(@AuthenticationPrincipal MealPrincipal p,@PathVariable int id,@RequestParam(required=false) Integer servings){return ok(kitchen.recipe(uid(p),id,servings));}
    @GetMapping("/recipes/{id}/feasibility") Result<?> feasibility(@AuthenticationPrincipal MealPrincipal p,@PathVariable int id,@RequestParam(required=false) Integer servings){var r=kitchen.recipe(uid(p),id,servings);return ok(Map.of("canCook",r.get("canCook"),"canCookWithSubstitutes",r.get("canCookWithSubstitutes"),"servings",r.get("servings")));}
    @GetMapping("/recipes/{id}/missing") Result<?> missing(@AuthenticationPrincipal MealPrincipal p,@PathVariable int id,@RequestParam(required=false) Integer servings){return ok(kitchen.recipe(uid(p),id,servings).get("ingredients"));}
    @GetMapping("/recipes/{id}/substitutes") Result<?> substitute(@AuthenticationPrincipal MealPrincipal p,@PathVariable int id){return ok(kitchen.recipe(uid(p),id,null).get("substitutes"));}
    @GetMapping("/use-first") Result<?> rescue(@AuthenticationPrincipal MealPrincipal p,@RequestParam(defaultValue="5") int days){if(days<1||days>30)throw new IllegalArgumentException("days must be 1–30.");return ok(kitchen.rescue(uid(p),days));}
    @GetMapping("/meal-plans") Result<?> plans(@AuthenticationPrincipal MealPrincipal p,@RequestParam LocalDate from,@RequestParam LocalDate to){return ok(Map.of("meals",kitchen.plan(uid(p),from,to),"dailyCalories",kitchen.calories(uid(p),from,to)));}
    @PostMapping("/meal-plans") @ResponseStatus(HttpStatus.CREATED) Result<?> addMeal(@AuthenticationPrincipal MealPrincipal p,@Valid @RequestBody Meal meal){return ok(Map.of("planId",kitchen.addMeal(uid(p),Map.of("plan_date",meal.date().toString(),"meal_type",meal.mealType(),"recipe_id",String.valueOf(meal.recipeId()),"servings",String.valueOf(meal.servings())))));}
    @DeleteMapping("/meal-plans/{id}") Result<?> removeMeal(@AuthenticationPrincipal MealPrincipal p,@PathVariable int id){kitchen.removeMeal(uid(p),id);return ok(Map.of("removed",true));}
    @PostMapping("/meal-plans/{id}/cook") Result<?> cook(@AuthenticationPrincipal MealPrincipal p,@PathVariable int id){kitchen.cookMeal(uid(p),id);return ok(Map.of("cooked",true));}
    @GetMapping("/grocery-lists") Result<?> lists(@AuthenticationPrincipal MealPrincipal p){return ok(kitchen.lists(uid(p)));}
    @GetMapping("/grocery-lists/{id}") Result<?> list(@AuthenticationPrincipal MealPrincipal p,@PathVariable int id){return ok(Map.of("list",kitchen.list(uid(p),id),"items",kitchen.items(uid(p),id)));}
    @PostMapping("/grocery-lists") @ResponseStatus(HttpStatus.CREATED) Result<?> newList(@AuthenticationPrincipal MealPrincipal p){return ok(Map.of("listId",kitchen.newList(uid(p))));}
    @PostMapping("/grocery-lists/from-recipe") Result<?> fromRecipe(@AuthenticationPrincipal MealPrincipal p,@Valid @RequestBody RecipeRequest req){return listResult(kitchen.recipeList(uid(p),req.recipeId(),req.servings()));}
    @PostMapping("/grocery-lists/from-plan") Result<?> fromPlan(@AuthenticationPrincipal MealPrincipal p,@Valid @RequestBody DateRange req){return listResult(kitchen.weekList(uid(p),req.from(),req.to()));}
    private Result<?> listResult(Integer id){var data=new HashMap<String,Object>();data.put("listId",id);data.put("created",id!=null);return ok(data);}
    @PostMapping("/grocery-lists/{id}/items") Result<?> addItem(@AuthenticationPrincipal MealPrincipal p,@PathVariable int id,@Valid @RequestBody ListItem item){kitchen.addListItem(uid(p),id,item.ingredientId(),item.quantity());return ok(Map.of("added",true));}
    @PostMapping("/grocery-lists/{id}/purchase") Result<?> buy(@AuthenticationPrincipal MealPrincipal p,@PathVariable int id,@Valid @RequestBody Purchase req){kitchen.buy(uid(p),id,req.ingredientId(),req.expiryDate());return ok(Map.of("purchased",true));}
    @GetMapping("/grocery-lists/{id}/prices") Result<?> costs(@AuthenticationPrincipal MealPrincipal p,@PathVariable int id){return ok(kitchen.compare(uid(p),id));}
    @GetMapping("/stores") Result<?> stores(){return ok(kitchen.stores());}
    @GetMapping("/stores/{id}/prices") Result<?> prices(@PathVariable int id){return ok(kitchen.prices(id));}
    @GetMapping("/waste") Result<?> waste(@AuthenticationPrincipal MealPrincipal p){return ok(kitchen.waste(uid(p)));}
    @ExceptionHandler(NoSuchElementException.class) @ResponseStatus(HttpStatus.NOT_FOUND) ApiError notFound(){return new ApiError("Resource not found.");}
    @ExceptionHandler({IllegalArgumentException.class,org.springframework.web.bind.MethodArgumentNotValidException.class,org.springframework.http.converter.HttpMessageNotReadableException.class,org.springframework.web.method.annotation.MethodArgumentTypeMismatchException.class}) @ResponseStatus(HttpStatus.BAD_REQUEST) ApiError invalid(){return new ApiError("Invalid input.");}
    @ExceptionHandler(org.springframework.dao.DuplicateKeyException.class) @ResponseStatus(HttpStatus.CONFLICT) ApiError duplicate(){return new ApiError("Resource already exists.");}
    @ExceptionHandler(org.springframework.dao.DataAccessException.class) @ResponseStatus(HttpStatus.CONFLICT) ApiError dataError(){return new ApiError("Operation could not be completed; check available stock and input.");}
}
