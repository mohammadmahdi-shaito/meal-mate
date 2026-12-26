package com.mealmate.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.mealmate.service.KitchenService;
import java.util.*;
import org.springframework.stereotype.Service;
import static com.mealmate.ai.Catalogue.*;
import static com.mealmate.service.Inputs.decimal;

@Service
class Recommendations {
    private final KitchenService kitchen;
    private final Catalogue catalogue;
    Recommendations(KitchenService kitchen, Catalogue catalogue) {
        this.kitchen = kitchen;
        this.catalogue = catalogue;
    }

    record Card(Map<String,Object> recipe, int servings, List<?> available, List<?> missing, List<?> swaps, List<String> gaps) {}

    @SuppressWarnings("unchecked")
    List<Card> find(int uid, JsonNode args) {
        ToolApi.fields(args,"filters","servings");
        var f = args.path("filters");
        var cards = new ArrayList<Card>();
        for (var m : match(catalogue.active(),f)) {
            Recipe r = m.recipe();
            int servings = args.has("servings") ? ToolApi.integer(args,"servings",100) : r.servings();
            var data = kitchen.recipe(uid,r.id(),servings);
            var needs = (List<Map<String,Object>>)data.get("ingredients");
            var missing = needs.stream().filter(row -> decimal(row.get("missing"))>0).toList();
            if (f.path("pantryOnly").asBoolean() && !missing.isEmpty()) continue;
            var swaps = (List<Map<String,Object>>)data.get("substitutes");
            var allowed = swaps.stream().filter(row -> !restricted(f) && terms(f,"exclude").stream()
                    .noneMatch(x -> contains(row.get("substitute").toString(),x)))
                    .filter(row -> missing.stream().anyMatch(p -> p.get("name").equals(row.get("ingredient")))).toList();
            cards.add(new Card(r.meta(),servings,needs.stream().filter(row -> decimal(row.get("have"))>0).toList(),
                missing,allowed,m.gaps()));
        }
        boolean exact = cards.stream().anyMatch(c -> c.gaps.isEmpty());
        return cards.stream().filter(c -> !exact || c.gaps.isEmpty())
            .sorted(Comparator.comparingInt((Card c)->c.gaps.size()).thenComparingInt(c->c.missing.size())).limit(4).toList();
    }
}
