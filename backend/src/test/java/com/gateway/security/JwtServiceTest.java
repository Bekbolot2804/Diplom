package com.gateway.security;

import com.gateway.config.AppProperties;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class JwtServiceTest {

    @Test
    void createsAndParsesToken() {
        var props = new AppProperties(
                new AppProperties.Jwt("test-secret-must-be-at-least-32-characters", 60_000L),
                "http://localhost:1",
                false,
                new AppProperties.SparkFreeze(true, 0.9),
                new AppProperties.Bank(0, 0, 0),
                new AppProperties.Cache(false),
                new AppProperties.Idempotency(false, 24));
        var jwt = new JwtService(props);
        String t = jwt.createToken("a@b.c", "USER");
        Claims c = jwt.parse(t);
        assertEquals("a@b.c", c.getSubject());
        assertEquals("USER", c.get("role", String.class));
    }
}
