package com.gateway.web;

import com.gateway.config.AppProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

/**
 * Unit-тест IdempotencyFilter.
 *
 * Сценарий: два POST /api/transactions с одним Idempotency-Key.
 * Ожидание: второй запрос возвращает кэшированный ответ без вызова FilterChain.
 */
class IdempotencyFilterTest {

    private RedisTemplate<String, String> redisTemplate;
    private ValueOperations<String, String> valueOps;
    private AppProperties appProperties;
    private IdempotencyFilter filter;

    @BeforeEach
    void setUp() {
        redisTemplate = mock(RedisTemplate.class);
        valueOps = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOps);

        appProperties = new AppProperties(
                new AppProperties.Jwt("dev-secret-must-be-at-least-32-characters-long", 86400000L),
                "http://localhost:8001",
                true,
                new AppProperties.SparkFreeze(true, 0.9),
                new AppProperties.Bank(20, 120, 0.02),
                new AppProperties.Cache(true),
                new AppProperties.Idempotency(true, 24)
        );
        filter = new IdempotencyFilter(redisTemplate, appProperties);
    }

    @Test
    void firstRequest_shouldPassThroughAndCacheResponse() throws Exception {
        // Кэш пуст (первый запрос)
        when(valueOps.get("idem:test-key-123")).thenReturn(null);

        var request = new MockHttpServletRequest("POST", "/api/transactions");
        request.addHeader("Idempotency-Key", "test-key-123");

        var response = new MockHttpServletResponse();

        var chain = mock(MockFilterChain.class);
        // Симулируем ответ downstream
        doAnswer(inv -> {
            var resp = inv.getArgument(1, jakarta.servlet.http.HttpServletResponse.class);
            resp.setStatus(200);
            resp.setContentType("application/json");
            var w = resp.getWriter();
            w.write("{\"id\":42,\"status\":\"COMPLETED\"}");
            w.flush();
            return null;
        }).when(chain).doFilter(any(), any());

        filter.doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getContentAsString()).contains("\"id\":42");
        verify(chain, times(1)).doFilter(any(), any());
        // Результат сохраняется в Redis
        verify(valueOps, times(1)).set(
                eq("idem:test-key-123"),
                contains("\"id\":42"),
                eq(Duration.ofHours(24))
        );
    }

    @Test
    void secondRequest_withSameKey_shouldReturnCachedResponseWithoutCallingChain() throws Exception {
        // Кэш уже заполнен (второй запрос)
        when(valueOps.get("idem:test-key-123")).thenReturn("{\"id\":42,\"status\":\"COMPLETED\"}");

        var request = new MockHttpServletRequest("POST", "/api/transactions");
        request.addHeader("Idempotency-Key", "test-key-123");

        var response = new MockHttpServletResponse();
        var chain = mock(MockFilterChain.class);

        filter.doFilter(request, response, chain);

        // Chain НЕ вызван — возвращён кэшированный ответ
        verify(chain, never()).doFilter(any(), any());

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getContentAsString()).contains("\"id\":42");
        assertThat(response.getHeader("X-Idempotency-Replayed")).isEqualTo("true");
    }

    @Test
    void requestWithoutIdempotencyKey_shouldPassThrough() throws Exception {
        var request = new MockHttpServletRequest("POST", "/api/transactions");

        var response = new MockHttpServletResponse();
        var chain = mock(MockFilterChain.class);

        filter.doFilter(request, response, chain);

        // Без ключа — всегда передаём дальше
        verify(chain, times(1)).doFilter(any(), any());
        verify(valueOps, never()).get(anyString());
    }
}
