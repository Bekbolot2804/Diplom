package com.gateway.service;

public enum DemoProfile {
    LEGIT,
    FRAUD;

    public static DemoProfile fromRequest(String value) {
        if (value == null || value.isBlank()) {
            return LEGIT;
        }
        return "FRAUD".equalsIgnoreCase(value.trim()) ? FRAUD : LEGIT;
    }
}
