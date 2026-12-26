package com.mealmate.ai;

import com.mealmate.config.MealPrincipal;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/assistant")
class AssistantApi {
    private final AssistantClient client;
    private final TurnGrants grants;

    AssistantApi(AssistantClient client, TurnGrants grants) {
        this.client = client;
        this.grants = grants;
    }

    record Prompt(@NotBlank @Size(max=2000) String message) {}

    @PostMapping
    Map<String,Object> ask(@AuthenticationPrincipal MealPrincipal user, @Valid @RequestBody Prompt input) {
        String key = grants.open(user.account().id());
        try {
            var answer = client.ask(input.message(), key);
            var data = new java.util.LinkedHashMap<>(grants.results(key));
            data.put("answer",answer);
            return data;
        } catch (RuntimeException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);
        } finally {
            grants.close(key);
        }
    }
}
