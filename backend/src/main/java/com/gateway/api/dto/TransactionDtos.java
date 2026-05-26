package com.gateway.api.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.List;

public class TransactionDtos {

    public record CreateRequest(
            @NotNull @DecimalMin("0.01") BigDecimal amount,
            String merchant,
            List<Double> features,
            /** Демо: LEGIT (по умолчанию) или FRAUD — подстановка обучающего профиля для ML */
            String demoProfile
    ) {}

    public record TransactionView(
            Long id,
            BigDecimal amount,
            String txType,
            String counterpartyEmail,
            String merchant,
            String status,
            String bankStatus,
            Double mlFraudScore,
            Boolean mlIsFraud,
            Double sparkFraudScore,
            Boolean sparkIsFraud,
            String createdAt
    ) {}
}
