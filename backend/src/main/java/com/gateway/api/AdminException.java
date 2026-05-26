package com.gateway.api;

public class AdminException extends RuntimeException {

    private final String code;
    private final int httpStatus;

    public AdminException(String code, String message, int httpStatus) {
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

    public static AdminException userNotFound() {
        return new AdminException("user_not_found", "Пользователь не найден", 404);
    }

    public static AdminException accountNotFound() {
        return new AdminException("account_not_found", "Счёт пользователя не найден", 404);
    }

    public static AdminException cannotDeleteAdmin() {
        return new AdminException(
                "cannot_delete_admin",
                "Нельзя удалить учётную запись администратора",
                400);
    }

    public static AdminException negativeBalance() {
        return new AdminException(
                "negative_balance",
                "Баланс не может быть отрицательным",
                400);
    }
}
