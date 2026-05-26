package com.gateway.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app")
public record AppProperties(
        Jwt jwt,
        String mlServiceUrl,
        boolean sparkScoreEnabled,
        SparkFreeze sparkFreeze,
        Bank bank,
        Cache cache,
        Idempotency idempotency
) {
    public record Jwt(String secret, long expirationMs) {}
    public record SparkFreeze(boolean enabled, double scoreThreshold) {}
    public record Bank(long delayMsMin, long delayMsMax, double failureRate) {}
    public record Cache(boolean enabled) {}
    public record Idempotency(boolean enabled, long ttlHours) {}
}
