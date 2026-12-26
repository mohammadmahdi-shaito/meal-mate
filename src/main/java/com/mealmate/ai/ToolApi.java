package com.mealmate.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.mealmate.service.KitchenService;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import static java.nio.charset.StandardCharsets.UTF_8;

@RestController
class ToolApi {
    private final String secret;
    private final TurnGrants grants;
    private final KitchenService kitchen;

    private final Recommendations recommendations;

    private final Planner planner;
    private final Proposals proposals;
    ToolApi(@Value("${AI_SERVICE_SECRET:}") String secret, TurnGrants grants, KitchenService kitchen, Recommendations recommendations, Planner planner, Proposals proposals) {
        this.proposals = proposals;
        this.planner = planner;
        this.recommendations = recommendations;
        this.secret = secret;
        this.grants = grants;
        this.kitchen = kitchen;
    }

    record Call(String name, JsonNode args) {}

    @PostMapping("/internal/ai/tools")
    Object call(@RequestHeader(value="Authorization", defaultValue="") String header,
                @RequestHeader(value="X-Turn", defaultValue="") String key, @RequestBody Call call) {
        if (secret.length() < 32 || !MessageDigest.isEqual(header.getBytes(UTF_8), ("Bearer "+secret).getBytes(UTF_8)))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        var grant = grants.use(key);
        int uid = grant.owner;
        var args = call.args();
        if (args == null || !args.isObject() || call.name() == null) throw new IllegalArgumentException();
        return switch (call.name()) {
            case "get_pantry" -> { fields(args); yield minimal(kitchen.pantry(uid)); }
            case "get_expiring_ingredients", "get_use_first_recipes" -> {
                fields(args,"days");
                int days = integer(args,"days",30);
                yield call.name().equals("get_expiring_ingredients") ? minimal(kitchen.expiring(uid,days)) : kitchen.rescue(uid,days);
            }
            case "search_recipes" -> {
                fields(args,"query");
                if (!args.path("query").isTextual()) throw new IllegalArgumentException();
                yield kitchen.recipes(uid,args.get("query").textValue(),null,false,false).stream().limit(60).toList();
            }
            case "get_recipe_details", "get_recipe_feasibility" -> {
                fields(args,"recipeId","servings");
                var recipe = kitchen.recipe(uid,integer(args,"recipeId",Integer.MAX_VALUE),
                        args.has("servings") ? integer(args,"servings",100) : null);
                yield call.name().equals("get_recipe_details") ? recipe :
                    Map.of("direct",recipe.get("canCook"),"estimatedWithSwaps",recipe.get("canCookWithSubstitutes"));
            }
            case "get_substitutions" -> { fields(args); yield kitchen.substitutes(); }
            case "get_meal_plan" -> {
                fields(args,"start","end");
                yield minimal(kitchen.plan(uid,LocalDate.parse(args.path("start").asText()),LocalDate.parse(args.path("end").asText())));
            }
            case "recommend" -> {
                var cards = recommendations.find(uid,args);
                grant.results.put("cards",cards);
                yield cards;
            }
            case "plan" -> {
                var plan=planner.generate(uid,args);
                grant.results.put("plan",plan);
                grant.results.put("planInput",args);
                yield Map.of("scheduled",plan.meals().stream().map(m->List.of(m.date(),m.type(),m.recipeId(),m.title())).toList(),
                    "shopping",plan.shopping(),"overBudgetOrIncomplete",plan.overBudget());
            }
            case "propose_action" -> {
                var action=proposals.action(uid,args);
                grant.results.put("action",action);
                grant.results.put("actionInput",args);
                yield action;
            }
            case "grocery_lists" -> { fields(args); yield minimal(kitchen.lists(uid)); }
            case "compare_list" -> {
                fields(args,"listId","filters");
                int id=integer(args,"listId",Integer.MAX_VALUE);
                var comparison=planner.compare(uid,id,args.path("filters"));
                grant.results.put("comparison",comparison);
                yield comparison;
            }
            case "ingredients" -> { fields(args); yield kitchen.ingredients(); }
            default -> throw new IllegalArgumentException();
        };
    }

    static void fields(JsonNode node, String... allowed) {
        var names = Set.of(allowed);
        node.fieldNames().forEachRemaining(name -> {
            if (!names.contains(name)) throw new IllegalArgumentException();
        });
    }

    static int integer(JsonNode node, String name, int max) {
        var value = node.path(name);
        if (!value.isInt() || value.intValue()<1 || value.intValue()>max) throw new IllegalArgumentException();
        return value.intValue();
    }

    private List<Map<String,Object>> minimal(List<Map<String,Object>> rows) {
        return rows.stream().limit(200).map(row -> {
            Map<String,Object> result = new LinkedHashMap<>(row);
            result.remove("user_id");
            return result;
        }).toList();
    }

    @ExceptionHandler({IllegalArgumentException.class, java.time.DateTimeException.class, NoSuchElementException.class})
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    void badRequest() {}
}
