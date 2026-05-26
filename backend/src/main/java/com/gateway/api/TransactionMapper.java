package com.gateway.api;

import com.gateway.api.dto.TransactionDtos;
import com.gateway.domain.Transaction;

public final class TransactionMapper {

    private TransactionMapper() {}

    public static TransactionDtos.TransactionView toView(Transaction t) {
        return new TransactionDtos.TransactionView(
                t.getId(),
                t.getAmount(),
                t.getTxType(),
                t.getCounterpartyEmail(),
                t.getMerchant(),
                t.getStatus(),
                t.getBankStatus(),
                t.getMlFraudScore(),
                t.getMlIsFraud(),
                t.getSparkFraudScore(),
                t.getSparkIsFraud(),
                t.getCreatedAt().toString()
        );
    }
}
