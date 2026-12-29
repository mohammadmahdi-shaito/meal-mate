package com.mealmate.ai;

import com.mealmate.config.MealPrincipal;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/assistant")
class AssistantApi {
    private static final Logger log = LoggerFactory.getLogger(AssistantApi.class);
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
        int uid = user.account().id();
        String key = grants.open(uid);
        UUID requestId = UUID.randomUUID();
        String stage = "history";
        try {
            var history = conversation.context(uid);
            stage = "ai";
            var answer = client.ask(input.message(), key, history, requestId);
            stage = "save";
            var data = new java.util.LinkedHashMap<>(grants.results(key));
            data.put("answer",answer);
            conversation.save(uid,input.message(),data);
            log.info("Assistant request={} completed",requestId);
            return data;
        } catch (RuntimeException e) {
            int status = e instanceof RestClientResponseException http ? http.getStatusCode().value() : 0;
            log.warn("Assistant request={} stage={} exception={} upstreamStatus={}",
                requestId,stage,e.getClass().getSimpleName(),status);
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);
        } finally {
            grants.close(key);
        }
    }
}
