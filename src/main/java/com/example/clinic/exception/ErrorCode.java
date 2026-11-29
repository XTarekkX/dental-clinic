package com.example.clinic.exception;

/**
 * Stable machine-readable codes sent in API error responses.
 * Serialized as their name (for example {@code PATIENT_NOT_FOUND}) so clients
 * can react to an error without parsing the human-readable message.
 */
public enum ErrorCode {

    // 404 — missing resources
    RESOURCE_NOT_FOUND,
    PATIENT_NOT_FOUND,
    APPOINTMENT_NOT_FOUND,
    INVOICE_NOT_FOUND,
    NOTE_NOT_FOUND,
    OPERATION_NOT_FOUND,
    EXPENSE_NOT_FOUND,
    USER_NOT_FOUND,
    FILE_NOT_FOUND,

    // 401 / 403 — authentication and authorization
    UNAUTHENTICATED,
    INVALID_CREDENTIALS,
    FORBIDDEN,

    // 400 / 405 — malformed or unsupported requests
    INVALID_REQUEST,
    VALIDATION_FAILED,
    METHOD_NOT_ALLOWED,

    // 409 / 422 — business conflicts
    CONFLICT,
    SCHEDULE_CONFLICT,
    DUPLICATE_RESOURCE,
    BUSINESS_RULE_VIOLATION,
    INVOICE_NOT_EDITABLE,
    PAYMENT_EXCEEDS_BALANCE,
    INVALID_STATUS_TRANSITION,

    // 500 — unexpected failures
    INTERNAL_ERROR
}
