package com.gateway.security;

import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;

/**
 * ЗИС.3 (ФСТЭК): защита от перебора паролей и DDoS на уровне приложения.
 * Используется Bucket4j с раздельными лимитами для /auth/login и остальных API.
 *
 * Лимиты:
 *  - /api/auth/login    — 5 запросов в минуту с одного IP (ИАФ.2)
 *  - прочие /api/**     — 300 запросов в минуту с одного IP
 */
@Component
public class RateLimitFilter extends OncePerRequestFilter {

    private final ConcurrentHashMap<String, Bucket> loginBuckets = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Bucket> apiBuckets = new ConcurrentHashMap<>();

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String uri = request.getRequestURI();
        return !uri.startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String ip = resolveIp(request);
        String uri = request.getRequestURI();

        boolean isLogin = uri.contains("/auth/login") || uri.contains("/auth/register");
        Bucket bucket = isLogin
                ? loginBuckets.computeIfAbsent(ip, k -> loginBucket())
                : apiBuckets.computeIfAbsent(ip, k -> apiBucket());

        if (bucket.tryConsume(1)) {
            chain.doFilter(request, response);
        } else {
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            response.setContentType("application/json");
            response.getWriter().write("{\"error\":\"Too many requests. Please try again later.\"}");
        }
    }

    private Bucket loginBucket() {
        return Bucket.builder()
                .addLimit(Bandwidth.builder()
                        .capacity(5)
                        .refillGreedy(5, Duration.ofMinutes(1))
                        .build())
                .build();
    }

    private Bucket apiBucket() {
        return Bucket.builder()
                .addLimit(Bandwidth.builder()
                        .capacity(300)
                        .refillGreedy(300, Duration.ofMinutes(1))
                        .build())
                .build();
    }

    private String resolveIp(HttpServletRequest req) {
        String xff = req.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isBlank()) {
            return xff.split(",")[0].trim();
        }
        return req.getRemoteAddr();
    }
}
