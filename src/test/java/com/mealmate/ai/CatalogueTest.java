package com.mealmate.ai;
import java.math.BigDecimal;
import java.util.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.mealmate.ai.Catalogue.*;

class CatalogueTest {
    final ObjectMapper json = new ObjectMapper();
    final List<Recipe> recipes = List.of(new Recipe(1,"Hot rice",2,new BigDecimal("420"),
        Map.of("taste","spicy","prep_minutes",25),List.of(new Part(1,"Rice","g",BigDecimal.TEN))));
    @Test void combinesFiltersAndLabelsNearMatches() {
        var match = match(recipes,json.valueToTree(Map.of("taste",List.of("spicy"),"required",List.of("rice"),
            "minKcal",400,"maxKcal",600,"maxMinutes",29)));
        assertTrue(match.getFirst().gaps().isEmpty());
        assertEquals(2,match(recipes,json.valueToTree(Map.of("required",List.of("chicken"),"difficulty",List.of("easy")))).getFirst().gaps().size());
    }
    @Test void unknownAllergyOrExcludedIsNeverFallback() {
        for(String key : List.of("exclude","allergies","diets"))
            assertTrue(match(recipes,json.valueToTree(Map.of(key,List.of("rice")))).isEmpty());
    }
}
