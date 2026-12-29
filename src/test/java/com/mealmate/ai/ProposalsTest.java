package com.mealmate.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mealmate.repository.Db;
import com.mealmate.service.KitchenService;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ProposalsTest {
    final Db db=mock(Db.class);
    final KitchenService kitchen=mock(KitchenService.class);
    final Proposals service=new Proposals(null,null,kitchen,db,new ObjectMapper());

    @Test void rejectsMissingForeignOrExpiredProposal() {
        when(db.one(anyString(),eq(3),eq("foreign"))).thenReturn(null);
        assertThrows(ResponseStatusException.class,()->service.decide(3,"foreign",true));
        verify(db).one(contains("user_id=? AND proposal_id=?"),eq(3),eq("foreign"));
        verifyNoInteractions(kitchen);
    }

    @Test void cancelDoesNotExecute() {
        when(db.one(anyString(),eq(3),eq("x"))).thenReturn(Map.of());
        when(db.update(anyString(),eq("cancelled"),eq(3),eq("x"))).thenReturn(1);
        assertEquals("cancelled",service.decide(3,"x",false).get("status"));
        verifyNoInteractions(kitchen);
    }

    @Test void rejectsChangedBatch() {
        when(db.one(anyString(),eq(3),eq("x"))).thenReturn(Map.of("payload",
            "{\"action\":{\"kind\":\"use\",\"id\":1,\"quantity\":1}}","preview","{}"));
        when(kitchen.pantry(3)).thenReturn(List.of(Map.of("pantry_item_id",1,"quantity",50)));
        assertThrows(ResponseStatusException.class,()->service.decide(3,"x",true));
        verify(kitchen,never()).useBatch(anyInt(),anyInt(),any());
    }
}
