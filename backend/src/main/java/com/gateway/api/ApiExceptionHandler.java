package com.gateway.api;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Map;

@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(PaymentException.class)
    public ResponseEntity<Map<String, String>> payment(PaymentException e) {
        return ResponseEntity.status(e.getHttpStatus())
                .body(Map.of("error", e.getCode(), "message", e.getMessage()));
    }

    @ExceptionHandler(AdminException.class)
    public ResponseEntity<Map<String, String>> admin(AdminException e) {
        return ResponseEntity.status(e.getHttpStatus())
                .body(Map.of("error", e.getCode(), "message", e.getMessage()));
    }
}
