package com.mealmate.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mealmate.planning.Inventory;
import com.mealmate.repository.Db;
import com.mealmate.service.KitchenService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static com.mealmate.ai.Catalogue.*;

class PlannerTest {
    LocalDate day=LocalDate.now().plusDays(2);
    Map<String,Object> batch(int id,int grams,int days) {
        return Map.of("ingredient_id",1,"pantry_item_id",id,"expiry_date",day.plusDays(days),"quantity",grams);
    }
    Recipe recipe(int id) {
        return new Recipe(id,"Meal "+id,4,BigDecimal.TEN,Map.of(),List.of(new Part(1,"Rice","g",new BigDecimal("400"))));
    }

    @Test void requestedAndFillShare400GramsFor600() {
        var kitchen=mock(KitchenService.class);
        var cat=mock(Catalogue.class);
        when(cat.active()).thenReturn(List.of(recipe(1),recipe(2),recipe(3)));
        when(kitchen.pantry(7)).thenReturn(List.of(batch(2,200,3),batch(1,200,0)));
        var planner=new Planner(cat,kitchen,mock(Db.class));
        var args=new ObjectMapper().valueToTree(Map.of("start",day.toString(),"end",day.plusDays(2).toString(),
            "slots",List.of("dinner"),"servings",2,"filters",Map.of(),"requested",List.of(2,3)));
        var plan=planner.generate(7,args);
        assertEquals(List.of(2,3,1),plan.meals().stream().map(Planner.Meal::recipeId).toList());
        assertEquals(new BigDecimal("200.00"),plan.shopping().getFirst().quantity());
        assertFalse(plan.estimate().complete());
    }

    @Test void substitutionCanOnlyConsumeOnceAndNeverAfterExpiry() {
        var stock=new Inventory(List.of(batch(1,100,0),batch(2,200,3)),
            List.of(Map.of("ingredient_id",2,"substitute_id",1,"ratio","0.5","name","Rice","base_unit","g")));
        var used=stock.allocate(day.plusDays(1),2,"Potato","g",new BigDecimal("300"),1,1,true);
        assertEquals(new BigDecimal("150.00"),used.swaps().getFirst().quantity());
        assertEquals(new BigDecimal("50.00"),Planner.apply(stock,day.plusDays(1),recipe(1),1,true).getFirst().missing());
    }

    @Test void perMealRounding() {
        var stock=new Inventory(List.of(),List.of());
        for(int i=0;i<3;i++) stock.allocate(day,1,"Rice","g",BigDecimal.TEN,1,3,false);
        assertEquals(new BigDecimal("9.99"),stock.shopping().getFirst().quantity());
    }
}
