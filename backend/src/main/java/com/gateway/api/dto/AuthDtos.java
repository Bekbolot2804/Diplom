package com.gateway.api.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class AuthDtos {

    public record RegisterRequest(
            @Email @NotBlank String email,
            @NotBlank @Size(min = 6, max = 128) String password
    ) {}

    public record LoginRequest(
            @Email @NotBlank String email,
            @NotBlank String password
    ) {}

    public record TokenResponse(String token) {}

    public record MeResponse(
            String email,
            String role,
            Long accountId,
            java.math.BigDecimal balance,
            String currency,
            boolean fraudFrozen
    ) {}
}
