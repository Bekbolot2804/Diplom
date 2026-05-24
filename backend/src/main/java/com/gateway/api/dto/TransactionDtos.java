package com.gateway.api.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.List;

public class TransactionDtos {

    public record CreateRequest(
            @NotNull @DecimalMin("0.01") BigDecimal amount,
            String merchant,
            List<Double> features
    ) {}

    public record TransactionView(
            Long id,
            BigDecimal amount,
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
