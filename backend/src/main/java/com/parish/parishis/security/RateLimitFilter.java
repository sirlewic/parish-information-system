package com.parish.parishis.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Per-IP request limits on the three public POST forms that can be abused by scripts:
 *   /login            50 per 15 minutes  (high on purpose: a church shares one IP; the per-account lockout is the strict one)
 *   /register         10 per hour
 *   /forgot-password   5 per hour
 *   /mfa/verify, /mfa/setup  30 per 15 minutes (the strict limit is per account, in MfaService)
 * Counts live in memory, so they reset when the app restarts. Fine for one server; use the reverse proxy for more.
 * The client IP is request.getRemoteAddr(). server.forward-headers-strategy=framework (application.properties)
 * makes that the X-Forwarded-For address when the app sits behind a proxy. Only keep that setting
 * when a proxy you control is in front, otherwise a caller could fake the header.
 * Not a Spring bean: SecurityConfig adds it to the security chain.
 */
public class RateLimitFilter extends OncePerRequestFilter {

    private record Rule(int max, long windowMillis) {}

    private static final Map<String, Rule> RULES = Map.of(
            "/login", new Rule(50, 15 * 60_000L),
            "/register", new Rule(10, 60 * 60_000L),
            "/forgot-password", new Rule(5, 60 * 60_000L),
            "/mfa/verify", new Rule(30, 15 * 60_000L),
            "/mfa/setup", new Rule(30, 15 * 60_000L));

    private final Map<String, Deque<Long>> hits = new ConcurrentHashMap<>();

    @Override
    protected boolean shouldNotFilter(HttpServletRequest r) {
        return !"POST".equals(r.getMethod()) || !RULES.containsKey(r.getServletPath());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        String path = req.getServletPath();
        Rule rule = RULES.get(path);
        long now = System.currentTimeMillis();
        if (hits.size() > 10_000) {
            purge(now);
        }
        Deque<Long> q = hits.computeIfAbsent(path + "|" + req.getRemoteAddr(), k -> new ArrayDeque<>());
        boolean allowed;
        synchronized (q) {
            while (!q.isEmpty() && now - q.peekFirst() > rule.windowMillis()) {
                q.pollFirst();
            }
            allowed = q.size() < rule.max();
            if (allowed) {
                q.addLast(now);
            }
        }
        if (!allowed) {
            res.setStatus(429);
            res.setHeader("Retry-After", String.valueOf(rule.windowMillis() / 1000));
            res.setContentType("text/plain;charset=UTF-8");
            res.getWriter().write("Too many attempts from this network. Please wait a while and try again.");
            return;
        }
        chain.doFilter(req, res);
    }

    private void purge(long now) {
        long longest = 60 * 60_000L;
        hits.entrySet().removeIf(e -> {
            synchronized (e.getValue()) {
                Long last = e.getValue().peekLast();
                return last == null || now - last > longest;
            }
        });
    }
}
