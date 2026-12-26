package com.mealmate.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.mealmate.repository.Db;
import java.math.BigDecimal;
import java.util.*;
import org.springframework.stereotype.Service;
import static com.mealmate.service.Inputs.number;
import static com.mealmate.ai.ToolApi.*;

@Service
class Catalogue {
    private final Db db;
    Catalogue(Db db) { this.db = db; }

    record Part(int id, String name, String unit, BigDecimal quantity) {}
    record Recipe(int id, String title, int servings, BigDecimal kcal, Map<String,Object> meta, List<Part> parts) {}
    record Match(Recipe recipe, List<String> gaps) {}

    List<Recipe> active() {
        var recipes = new LinkedHashMap<Integer,Recipe>();
        for (var row : db.rows("""
            SELECT r.recipe_id,r.title,r.servings,r.calories_per_serving,m.prep_minutes,m.cuisine,m.taste,
              m.difficulty,m.diets,m.free_of,COALESCE(m.source,'unknown') source,
              COALESCE(m.calorie_source,'unknown') calorie_source
            FROM recipe r LEFT JOIN recipe_metadata m ON r.recipe_id=m.recipe_id
            WHERE r.is_active ORDER BY r.recipe_id
            """)) {
            int id = number(row.get("recipe_id"));
            recipes.put(id,new Recipe(id,row.get("title").toString(),number(row.get("servings")),
                (BigDecimal)row.get("calories_per_serving"),row,new ArrayList<>()));
        }
        for (var row : db.rows("""
            SELECT ri.*,i.name,i.base_unit FROM recipe_ingredient ri JOIN ingredient i USING(ingredient_id)
            ORDER BY ri.recipe_id,ri.ingredient_id
            """)) {
            var recipe = recipes.get(number(row.get("recipe_id")));
            if (recipe != null) recipe.parts.add(new Part(number(row.get("ingredient_id")),row.get("name").toString(),
                row.get("base_unit").toString(),(BigDecimal)row.get("required_quantity")));
        }
        return recipes.values().stream().filter(r -> !r.parts.isEmpty()).toList();
    }

    static List<String> terms(JsonNode args,String key) {
        if (!args.has(key)) return List.of();
        var node = args.get(key);
        if (!node.isArray() || node.size()>32) throw new IllegalArgumentException();
        List<String> result = new ArrayList<>();
        for (var term : node) {
            if (!term.isTextual() || term.asText().isBlank() || term.asText().length()>150) throw new IllegalArgumentException();
            result.add(term.asText().strip().toLowerCase(Locale.ROOT));
        }
        return result;
    }

    static boolean contains(String text, String term) { return text.toLowerCase(Locale.ROOT).contains(term); }

    static boolean restricted(JsonNode filter) {
        return !terms(filter,"diets").isEmpty() || !terms(filter,"allergies").isEmpty();
    }

    private static boolean tags(Recipe r, String column, List<String> wanted) {
        var known = Objects.toString(r.meta.get(column),"").toLowerCase(Locale.ROOT).split("\\s*,\\s*");
        return Arrays.asList(known).containsAll(wanted);
    }

    static List<Match> match(List<Recipe> recipes, JsonNode f) {
        if (!f.isObject()) throw new IllegalArgumentException();
        fields(f,"required","exclude","allergies","diets","taste","cuisine","difficulty","minKcal","maxKcal","maxMinutes","pantryOnly");
        for (String field : List.of("minKcal","maxKcal","maxMinutes"))
            if (f.has(field)) integer(f,field,100000);
        if (f.has("pantryOnly") && !f.get("pantryOnly").isBoolean()) throw new IllegalArgumentException();
        List<Match> results = new ArrayList<>();
        for (var r : recipes) {
            if (restricted(f) && (!"verified".equals(r.meta.get("source")) ||
                    !tags(r,"diets",terms(f,"diets")) || !tags(r,"free_of",terms(f,"allergies")))) continue;
            if (terms(f,"exclude").stream().anyMatch(x -> r.parts.stream().anyMatch(p -> contains(p.name,x)))) continue;
            List<String> gaps = new ArrayList<>();
            for (String x : terms(f,"required"))
                if (r.parts.stream().noneMatch(p -> contains(p.name,x))) gaps.add("Does not include "+x);
            for (String field : List.of("taste","cuisine","difficulty"))
                if (!tags(r,field,terms(f,field))) gaps.add(field+" missing or different");
            if (f.has("maxMinutes") && (r.meta.get("prep_minutes")==null ||
                    number(r.meta.get("prep_minutes"))>f.get("maxMinutes").asInt())) gaps.add("Prep time unknown or too long");
            if (r.kcal.compareTo(BigDecimal.valueOf(f.path("minKcal").asInt()))<0 ||
                r.kcal.compareTo(BigDecimal.valueOf(f.path("maxKcal").asInt(100000)))>0) gaps.add("Outside calorie range");
            results.add(new Match(r,gaps));
        }
        return results;
    }
}
