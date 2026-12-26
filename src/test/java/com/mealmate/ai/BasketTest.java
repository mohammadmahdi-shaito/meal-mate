package com.mealmate.ai;

import com.mealmate.repository.Db;
import com.mealmate.planning.Inventory.Use;
import java.math.BigDecimal;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;

class BasketTest {
    Map<String,Object> offer(int id,int cost) {
        return Map.of("ingredient_id",id,"store_id",1,"name","Shop","delivery_fee",BigDecimal.ONE,
            "pack_size",BigDecimal.TEN,"price",BigDecimal.valueOf(cost),"source","sample","updated_on","2026-01-01");
    }

    @Test void swapCostsIncludeWholePacksAndMergedDemand() {
        Db db=mock(Db.class);
        when(db.rows(anyString())).thenReturn(List.of(offer(1,5),offer(2,2)));
        var basket=new Basket(db);
        var items=List.of(new Use(1,"Rice",new BigDecimal("11"),"g"),new Use(2,"Bulgur",BigDecimal.ONE,"g"));
        var swaps=List.<Map<String,Object>>of(Map.of("ingredient_id",1,"substitute_id",2,"name","Bulgur",
            "base_unit","g","ratio","0.5"));
        assertEquals(BigDecimal.valueOf(13),basket.quote(items).total());
        var option=basket.savings(items,swaps).getFirst();
        assertEquals(3,option.estimate().total().intValueExact());
        assertEquals(new BigDecimal("5.50"),option.replacement().quantity());
    }
}
