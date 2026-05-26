package com.gateway.api;

public class PaymentException extends RuntimeException {

    private final String code;
    private final int httpStatus;

    public PaymentException(String code, String message, int httpStatus) {
        super(message);
        this.code = code;
        this.httpStatus = httpStatus;
    }

    public String getCode() {
        return code;
    }

    public int getHttpStatus() {
        return httpStatus;
    }

    public static PaymentException insufficientBalance() {
        return new PaymentException(
                "insufficient_balance",
                "Недостаточно средств на счёте для этой операции",
                400);
    }

    public static PaymentException accountFrozen() {
        return new PaymentException(
                "account_frozen",
                "Счёт заморожен после проверки Spark. Обратитесь к администратору.",
                403);
    }

    public static PaymentException selfTransfer() {
        return new PaymentException(
                "self_transfer",
                "Нельзя перевести средства на свой же счёт",
                400);
    }

    public static PaymentException recipientNotFound() {
        return new PaymentException(
                "recipient_not_found",
                "Получатель не найден",
                404);
    }
}
