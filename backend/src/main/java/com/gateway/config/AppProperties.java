package com.gateway.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app")
public record AppProperties(
        Jwt jwt,
        String mlServiceUrl,
        boolean sparkScoreEnabled,
        Bank bank
) {
    public record Jwt(String secret, long expirationMs) {}
    public record Bank(long delayMsMin, long delayMsMax, double failureRate) {}
}
