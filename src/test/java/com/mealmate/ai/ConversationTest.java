package com.mealmate.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mealmate.repository.Db;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ConversationTest {
    @Test void scopeAndNoGrantsInContext() {
        var db=mock(Db.class);
        var service=new Conversation(db,new Proposals(null,null,null,db,new ObjectMapper()));
        when(db.rows(contains("m.user_id=?"),eq(7),eq(4))).thenReturn(List.of(Map.of(
            "prompt","my dinner","result","{\"answer\":\"Rice\",\"proposalId\":\"private\"}","decision","cancelled")));
        assertEquals("Rice",service.context(7).getLast().get("content"));
        assertTrue(service.context(8).isEmpty());
        assertFalse(service.history(7,4).getFirst().result().has("proposalId"));
        service.clear(7);
        verify(db).update("DELETE FROM ai_message WHERE user_id=?",7);
        verify(db).update("DELETE FROM ai_proposal WHERE user_id=?",7);
    }
}
