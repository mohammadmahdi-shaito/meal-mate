package com.mealmate.config;

import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.util.*;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** Single-instance bounds for expensive authentication and registration operations. */
@Component
@org.springframework.core.annotation.Order(-110)
public class AbuseFilter extends OncePerRequestFilter {
    private final Map<String,Deque<Long>> attempts = new HashMap<>();

    synchronized boolean admit(String key,long now,int maximum) {
        long cutoff=now-60000;
        attempts.values().removeIf(q -> q.getLast()<=cutoff);
        if(attempts.size()>=10000 && !attempts.containsKey(key)) return false;
        var times=attempts.computeIfAbsent(key,k -> new ArrayDeque<>());
        times.removeIf(time -> time<=cutoff);
        if (times.size()>=maximum) return false;
        times.add(now);
        return true;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req,HttpServletResponse res,FilterChain chain)
            throws ServletException,IOException {
        String path=req.getServletPath();
        if ("POST".equals(req.getMethod()) && ("/login".equals(path) || "/register".equals(path)) &&
            !admit(path+":"+req.getRemoteAddr(),System.currentTimeMillis(),"/login".equals(path)?40:10)) {
            res.setHeader("Retry-After","60");
            res.sendError(429);
            return;
        }
        chain.doFilter(req,res);
    }
}
