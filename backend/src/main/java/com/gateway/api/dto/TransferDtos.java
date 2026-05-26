package com.gateway.api.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public class TransferDtos {

    public record RecipientView(Long userId, String email) {}

    public record CreateTransferRequest(
            @NotNull Long recipientUserId,
            @NotNull @DecimalMin("0.01") BigDecimal amount,
            String demoProfile
    ) {}

    public record TransferView(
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
