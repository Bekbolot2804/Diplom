package com.gateway.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * ЗИС.3 (ФСТЭК): защита от перебора паролей и DDoS на уровне приложения.
 * Реализован через Redis INCR + EXPIRE (Lua-скрипт — атомарная операция).
 *
 * Преимущество перед in-memory: работает при нескольких инстансах backend.
 *
 * Лимиты:
 *  - /api/auth/login, /api/auth/register — 5 запросов в минуту с одного IP (ИАФ.2)
 *  - прочие /api/**                       — 300 запросов в минуту с одного IP
 */
@Component
public class RateLimitFilter extends OncePerRequestFilter {

    private static final int LOGIN_LIMIT = 5;
    private static final int API_LIMIT   = 300;
    private static final int WINDOW_SEC  = 60;

    /**
     * Lua-скрипт: атомарно увеличивает счётчик и выставляет TTL при первом обращении.
     * Возвращает текущее значение счётчика.
     */
    private static final DefaultRedisScript<Long> RATE_SCRIPT;
    static {
        RATE_SCRIPT = new DefaultRedisScript<>();
        RATE_SCRIPT.setScriptText(
                "local c = redis.call('INCR', KEYS[1]) " +
                "if c == 1 then redis.call('EXPIRE', KEYS[1], ARGV[1]) end " +
                "return c"
        );
        RATE_SCRIPT.setResultType(Long.class);
    }

    private final RedisTemplate<String, String> redisTemplate;

    public RateLimitFilter(RedisTemplate<String, String> redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String ip  = resolveIp(request);
        String uri = request.getRequestURI();
        boolean isAuth = uri.contains("/auth/login") || uri.contains("/auth/register");

        String key  = isAuth ? "rl:login:" + ip : "rl:api:" + ip;
        int    limit = isAuth ? LOGIN_LIMIT : API_LIMIT;

        Long count = redisTemplate.execute(RATE_SCRIPT,
                List.of(key),
                String.valueOf(WINDOW_SEC));

        if (count == null || count <= limit) {
            chain.doFilter(request, response);
        } else {
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            response.setContentType("application/json");
            response.getWriter().write("{\"error\":\"Too many requests. Please try again later.\"}");
        }
    }

    private String resolveIp(HttpServletRequest req) {
        String xff = req.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isBlank()) {
            return xff.split(",")[0].trim();
        }
        return req.getRemoteAddr();
    }
}
