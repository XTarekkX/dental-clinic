package com.example.clinic.exception;

import java.util.Map;

public class PaymentExceedsBalanceException extends RuntimeException {

    private final Map<String, Object> context;

    public PaymentExceedsBalanceException(String message) {
        this(message, Map.of());
    }

    public PaymentExceedsBalanceException(String message, Map<String, Object> context) {
        super(message);
        this.context = context == null ? Map.of() : context;
    }

    /** Safe values the UI can use, e.g. the remaining balance. */
    public Map<String, Object> getContext() {
        return context;
    }
}
