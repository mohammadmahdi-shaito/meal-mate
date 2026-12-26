package com.mealmate.ai;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;

class TurnGrantsTest {
    @Test void grantIsScopedBoundedAndRevoked() {
        var grants = new TurnGrants();
        String key = grants.open(7);
        for (int i=0; i<8; i++) assertEquals(7, grants.use(key).owner);
        assertThrows(ResponseStatusException.class, () -> grants.use(key));
        String other = grants.open(2);
        grants.close(other);
        assertThrows(ResponseStatusException.class, () -> grants.use(other));
        for (int i=0; i<9; i++) grants.open(7);
        assertThrows(ResponseStatusException.class, () -> grants.open(7));
    }

    @Test void disabledWithoutSecret() {
        var client = new AssistantClient("http://localhost", "");
        assertThrows(IllegalStateException.class, () -> client.ask("hello","grant",java.util.List.of(),java.util.UUID.randomUUID()));
    }
}
