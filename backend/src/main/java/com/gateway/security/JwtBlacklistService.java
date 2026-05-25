package com.gateway.security;

import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.Date;

/**
 * JWT Blacklist через Redis.
 *
 * При logout кладёт jti (или весь токен как ключ) в Redis с TTL = оставшееся
 * время жизни токена. JwtAuthFilter проверяет наличие ключа перед аутентификацией.
 *
 * Паттерн: key = "jwt:bl:{token}", value = "1", TTL = expiration - now.
 */
@Service
public class JwtBlacklistService {

    private static final String PREFIX = "jwt:bl:";

    private final RedisTemplate<String, String> redisTemplate;
    private final JwtService jwtService;

    public JwtBlacklistService(RedisTemplate<String, String> redisTemplate,
                                JwtService jwtService) {
        this.redisTemplate = redisTemplate;
        this.jwtService = jwtService;
    }

    /**
     * Добавить токен в blacklist до истечения его срока действия.
     */
    public void blacklist(String token) {
        try {
            var claims = jwtService.parse(token);
            Date exp = claims.getExpiration();
            long ttlSeconds = Duration.between(Instant.now(), exp.toInstant()).getSeconds();
            if (ttlSeconds > 0) {
                redisTemplate.opsForValue().set(PREFIX + token, "1", Duration.ofSeconds(ttlSeconds));
            }
        } catch (Exception ignored) {
            // невалидный токен — всё равно попытка добавить ничего не испортит
        }
    }

    /**
     * Проверить, находится ли токен в blacklist.
     */
    public boolean isBlacklisted(String token) {
        return Boolean.TRUE.equals(redisTemplate.hasKey(PREFIX + token));
    }
}
