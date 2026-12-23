package com.apisentinel.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

/** Bounded, in-memory fixed-window protection for a single app instance.
 *  An edge proxy should also enforce limits and reject oversized requests. */
public class RequestRateLimit extends OncePerRequestFilter {
    private static final long WINDOW = 60_000;
    private record Bucket(long window, int count) {}
    private final Map<String, Bucket> buckets = new HashMap<>();
    private long lastWindow = -1;

    synchronized boolean allow(String key, long now, int limit, int globalLimit) {
        long window = now / WINDOW;
        if (window != lastWindow) {
            buckets.clear();
            lastWindow = window;
        }
        String globalKey = key.substring(0,key.indexOf('|')+1) + "GLOBAL";
        int global = buckets.getOrDefault(globalKey,new Bucket(window,0)).count();
        int count = buckets.getOrDefault(key,new Bucket(window,0)).count();
        if (global >= globalLimit || count >= limit || (!buckets.containsKey(key) && buckets.size() >= 4096)) return false;
        buckets.put(key,new Bucket(window,count+1));
        buckets.put(globalKey,new Bucket(window,global+1));
        return true;
    }

    @Override protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String path = request.getServletPath();
        boolean signup = "POST".equals(request.getMethod()) && "/api/auth/register".equals(path);
        boolean login = "POST".equals(request.getMethod()) && "/login".equals(path);
        boolean run = "POST".equals(request.getMethod()) && "/api/checks/run".equals(path);
        boolean csrf = "GET".equals(request.getMethod()) && "/api/auth/csrf".equals(path);
        if (signup || login || run || csrf) {
            String kind = signup ? "signup" : login ? "login" : run ? "run" : "csrf";
            // Use the servlet connection identity, not a directly supplied X-Forwarded-For header.
            if (!allow(kind+"|"+request.getRemoteAddr(),System.currentTimeMillis(),
                    signup ? 5 : login ? 12 : run ? 6 : 60, signup ? 30 : login ? 100 : run ? 60 : 300)) {
                response.setStatus(429);
                response.setHeader("Retry-After", "60");
                response.setContentType("application/json");
                response.getWriter().write("{\"message\":\"Too many requests. Try again in one minute.\"}");
                return;
            }
        }
        chain.doFilter(request,response);
    }
}
