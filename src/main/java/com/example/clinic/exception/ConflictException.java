package com.example.clinic.exception;

import java.util.Map;

public class ConflictException extends RuntimeException {

    private final Map<String, Object> context;

    public ConflictException(String message) {
        this(message, Map.of());
    }

    public ConflictException(String message, Map<String, Object> context) {
        super(message);
        this.context = context == null ? Map.of() : context;
    }

    /** Safe values the UI can use, e.g. the clashing time slot. */
    public Map<String, Object> getContext() {
        return context;
    }
}
