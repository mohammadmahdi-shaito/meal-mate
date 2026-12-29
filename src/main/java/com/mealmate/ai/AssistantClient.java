package com.mealmate.ai;

import java.time.Duration;
import java.util.Map;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class AssistantClient {
    private static final Logger log = LoggerFactory.getLogger(AssistantClient.class);
    private final RestClient http;
    private final String secret;

    public AssistantClient(@Value("${AI_URL:http://127.0.0.1:8000}") String url,
                           @Value("${AI_SERVICE_SECRET:}") String secret) {
        this.secret = secret;
        if (secret.length() < 32) {
            log.warn("Assistant disabled. AI_SERVICE_SECRET must have at least 32 characters on both services.");
        }
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(2));
        factory.setReadTimeout(Duration.ofSeconds(40));
        http = RestClient.builder().baseUrl(url).requestFactory(factory).build();
    }

    record Answer(String answer) {}

    String ask(String message, String grant, List<Map<String,String>> history, UUID requestId) {
        if (secret.length() < 32) throw new IllegalStateException();
        Answer answer = http.post().uri("/turn").header("X-Request-ID",requestId.toString())
            .headers(h -> h.setBearerAuth(secret))
            .body(Map.of("message", message, "grant", grant, "history",history)).retrieve().body(Answer.class);
        if (answer == null || answer.answer() == null || answer.answer().length() > 6000)
            throw new IllegalStateException();
        return answer.answer();
    }
}
