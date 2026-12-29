package com.mealmate.ai;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
class TurnGrants {
    private final Map<String,Grant> grants = new ConcurrentHashMap<>();
    private final Map<Integer,Deque<Instant>> recent = new HashMap<>();

    static class Grant {
        final int owner;
        final Instant expires = Instant.now().plusSeconds(40);
        int calls;
        final Map<String,Object> results = new ConcurrentHashMap<>();
        Grant(int owner) { this.owner = owner; }
    }

    synchronized String open(int uid) {
        var now = Instant.now();
        recent.values().removeIf(times -> times.getLast().isBefore(now.minusSeconds(60)));
        var times = recent.computeIfAbsent(uid, k -> new ArrayDeque<>());
        times.removeIf(time -> time.isBefore(now.minusSeconds(60)));
        if (times.size() >= 10 || grants.size() >= 24)
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS);
        times.add(now);
        String key = UUID.randomUUID().toString();
        grants.put(key, new Grant(uid));
        return key;
    }

    synchronized Grant use(String key) {
        Grant grant = grants.get(key);
        if (grant == null || !grant.expires.isAfter(Instant.now()) || ++grant.calls > 8)
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        return grant;
    }

    Map<String,Object> results(String key) { return grants.get(key).results; }

    void close(String key) { grants.remove(key); }
}
