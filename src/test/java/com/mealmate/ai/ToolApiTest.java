package com.mealmate.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mealmate.service.KitchenService;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ToolApiTest {
    final TurnGrants grants = new TurnGrants();
    final String key = grants.open(5), secret = "t".repeat(36);
    final KitchenService kitchen = mock(KitchenService.class);
    final ToolApi api = new ToolApi(secret,grants,kitchen,null,null,null);
    ToolApi.Call call(String name, Map<String,Object> args) {
        return new ToolApi.Call(name,new ObjectMapper().valueToTree(args));
    }
    @Test void noIdentityOverrideOrArbitraryTool() {
        assertThrows(IllegalArgumentException.class, () -> api.call("Bearer "+secret,key,call("get_pantry",Map.of("userId",3))));
        assertThrows(IllegalArgumentException.class, () -> api.call("Bearer "+secret,key,call("cook",Map.of())));
        assertThrows(ResponseStatusException.class, () -> api.call("",key,call("get_pantry",Map.of())));
        verifyNoInteractions(kitchen);
    }
    @Test void readsOnlyOwnerAndMinimizesData() {
        when(kitchen.pantry(5)).thenReturn(List.of(Map.of("user_id",5,"quantity",10)));
        assertEquals(List.of(Map.of("quantity",10)),api.call("Bearer "+secret,key,call("get_pantry",Map.of())));
    }
}
