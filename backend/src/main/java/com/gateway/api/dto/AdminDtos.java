package com.gateway.api.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.Instant;

public class AdminDtos {

    public record UpdateBalanceRequest(
            @NotNull @DecimalMin("0") BigDecimal balance
    ) {}

    public record UserView(
            Long id,
            String email,
            String role,
            BigDecimal balance,
            String currency,
            boolean fraudFrozen,
            Instant fraudFrozenAt,
            String fraudFrozenReason,
            Long fraudFrozenTxId
    ) {}
}
