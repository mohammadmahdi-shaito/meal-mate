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

    private final Proposals proposals;
    private final Conversation conversation;
    AssistantApi(AssistantClient client, TurnGrants grants, Proposals proposals, Conversation conversation) {
        this.conversation=conversation;
        this.proposals=proposals;
        this.client = client;
        this.grants = grants;
    }

    @PostMapping("/proposals/{id}/{decision:confirm|cancel}")
    Map<String,Object> decide(@AuthenticationPrincipal MealPrincipal user,@PathVariable java.util.UUID id,
                              @PathVariable String decision) {
        try { return proposals.decide(user.account().id(),id.toString(),decision.equals("confirm")); }
        catch (RuntimeException e) { throw new ResponseStatusException(HttpStatus.CONFLICT); }
    }

    @GetMapping("/history")
    java.util.List<Conversation.Turn> history(@AuthenticationPrincipal MealPrincipal user) {
        return conversation.history(user.account().id(),30);
    }

    @DeleteMapping("/history")
    void clear(@AuthenticationPrincipal MealPrincipal user) {
        conversation.clear(user.account().id());
    }

    record Prompt(@NotBlank @Size(max=2000) String message) {}

    @PostMapping
    Map<String,Object> ask(@AuthenticationPrincipal MealPrincipal user, @Valid @RequestBody Prompt input) {
        String key = grants.open(user.account().id());
        try {
            var answer = client.ask(input.message(), key, conversation.context(user.account().id()));
            var data = new java.util.LinkedHashMap<>(grants.results(key));
            data.put("answer",answer);
            conversation.save(user.account().id(),input.message(),data);
            return data;
        } catch (RuntimeException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);
        } finally {
            grants.close(key);
        }
    }
}
