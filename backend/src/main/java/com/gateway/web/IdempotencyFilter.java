package com.gateway.web;

import com.gateway.config.AppProperties;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingResponseWrapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * Идемпотентность платежей через Redis.
 *
 * Если клиент передаёт заголовок {@code Idempotency-Key} при POST /api/transactions:
 *  1. Ищет key="idem:{key}" в Redis.
 *  2. Если найден — возвращает сохранённый ответ (HTTP 200) без повторного вызова сервиса.
 *  3. Если не найден — пропускает запрос дальше, сохраняет ответ в Redis с TTL 24ч.
 *
 * Закрывает проблему двойного списания при ретрае клиента (double-spend).
 * Feature flag: app.idempotency.enabled (application.yml).
 */
@Component
public class IdempotencyFilter extends OncePerRequestFilter {

    private static final String HEADER = "Idempotency-Key";
    private static final String PREFIX = "idem:";

    private final RedisTemplate<String, String> redisTemplate;
    private final AppProperties appProperties;

    public IdempotencyFilter(RedisTemplate<String, String> redisTemplate,
                             AppProperties appProperties) {
        this.redisTemplate = redisTemplate;
        this.appProperties = appProperties;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if (!appProperties.idempotency().enabled()) {
            return true;
        }
        if (!HttpMethod.POST.matches(request.getMethod())) {
            return true;
        }
        String uri = request.getRequestURI();
        return !uri.startsWith("/api/transactions") && !uri.startsWith("/api/transfers");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String idempotencyKey = request.getHeader(HEADER);
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            chain.doFilter(request, response);
            return;
        }

        String redisKey = PREFIX + idempotencyKey;

        // Попытка найти кэшированный ответ
        String cached = redisTemplate.opsForValue().get(redisKey);
        if (cached != null) {
            response.setStatus(HttpServletResponse.SC_OK);
            response.setContentType("application/json;charset=UTF-8");
            response.setHeader("X-Idempotency-Replayed", "true");
            response.getWriter().write(cached);
            return;
        }

        // Пропускаем запрос и перехватываем ответ
        var wrapped = new ContentCachingResponseWrapper(response);
        chain.doFilter(request, wrapped);

        if (wrapped.getStatus() >= 200 && wrapped.getStatus() < 300) {
            byte[] body = wrapped.getContentAsByteArray();
            if (body.length > 0) {
                String bodyStr = new String(body, StandardCharsets.UTF_8);
                long ttlHours = appProperties.idempotency().ttlHours();
                redisTemplate.opsForValue().set(redisKey, bodyStr, Duration.ofHours(ttlHours));
            }
        }
        wrapped.copyBodyToResponse();
    }
}
