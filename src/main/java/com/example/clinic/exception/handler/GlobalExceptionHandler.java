package com.example.clinic.exception.handler;

import com.example.clinic.dto.response.ApiErrorResponse;
import com.example.clinic.exception.*;
import com.example.clinic.exception.handler.ErrorMessageCatalog.ErrorDetails;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.authorization.AuthorizationDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.List;
import java.util.Map;

// @RestControllerAdvice means: watch ALL controllers for exceptions
@Slf4j
@RequiredArgsConstructor
@RestControllerAdvice
public class GlobalExceptionHandler {

    private final ApiErrorWriter errorWriter;

    // ── 404 Not Found ──────────────────────────────────────────
    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleNotFound(
            ResourceNotFoundException ex, HttpServletRequest request) {
        log.warn("Resource not found: {}", ex.getMessage());
        ErrorDetails error = ErrorMessageCatalog.forException(ex);
        return errorWriter.write(HttpStatus.NOT_FOUND, error.code(), error.message(), request);
    }

    // ── 401 Wrong username or password ─────────────────────────
    @ExceptionHandler(InvalidCredentialsException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidCredentials(
            InvalidCredentialsException ex, HttpServletRequest request) {
        log.warn("Invalid credentials attempt: {}", ex.getMessage());
        ErrorDetails error = ErrorMessageCatalog.forException(ex);
        return errorWriter.write(HttpStatus.UNAUTHORIZED, error.code(), error.message(), request);
    }

    // ── 409 Duplicate data ─────────────────────────────────────
    @ExceptionHandler(DuplicateResourceException.class)
    public ResponseEntity<ApiErrorResponse> handleDuplicate(
            DuplicateResourceException ex, HttpServletRequest request) {
        log.warn("Duplicate resource: {}", ex.getMessage());
        ErrorDetails error = ErrorMessageCatalog.forException(ex);
        return errorWriter.write(HttpStatus.CONFLICT, error.code(), error.message(), request);
    }

    // ── 400 Business rule violated ─────────────────────────────
    @ExceptionHandler(BusinessRuleException.class)
    public ResponseEntity<ApiErrorResponse> handleBusinessRule(
            BusinessRuleException ex, HttpServletRequest request) {
        log.warn("Business rule violation: {}", ex.getMessage());
        ErrorDetails error = ErrorMessageCatalog.forException(ex);
        return errorWriter.write(HttpStatus.BAD_REQUEST, error.code(), error.message(), request);
    }

    // ── 400 Validation errors (@Valid failed) ──────────────────
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiErrorResponse> handleValidation(
            MethodArgumentNotValidException ex, HttpServletRequest request) {

        List<ApiErrorResponse.FieldError> fieldErrors = ex.getBindingResult()
                .getFieldErrors()
                .stream()
                .map(error -> new ApiErrorResponse.FieldError(
                        error.getField(), friendlyValidationMessage(error)))
                .toList();

        log.warn("Validation failed for {} field(s)", fieldErrors.size());
        ErrorDetails error = ErrorMessageCatalog.forException(ex);
        return errorWriter.write(HttpStatus.BAD_REQUEST, error.code(), error.message(),
                request, fieldErrors, Map.of());
    }

    // ── 403 Forbidden ──────────────────────────────────────────
    @ExceptionHandler(AuthorizationDeniedException.class)
    public ResponseEntity<ApiErrorResponse> handleForbidden(
            AuthorizationDeniedException ex, HttpServletRequest request) {
        log.warn("Authorization denied: {}", ex.getMessage());
        ErrorDetails error = ErrorMessageCatalog.forException(ex);
        return errorWriter.write(HttpStatus.FORBIDDEN, error.code(), error.message(), request);
    }

    // ── 404 Unknown route ──────────────────────────────────────
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleNoResource(
            NoResourceFoundException ex, HttpServletRequest request) {
        log.warn("No resource found: {}", ex.getMessage());
        return errorWriter.write(HttpStatus.NOT_FOUND, ErrorCode.RESOURCE_NOT_FOUND,
                "We couldn't find that page or resource.", request);
    }

    // ── 405 Wrong HTTP method ──────────────────────────────────
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiErrorResponse> handleMethodNotSupported(
            HttpRequestMethodNotSupportedException ex, HttpServletRequest request) {
        log.warn("Method not supported: {}", ex.getMessage());
        return errorWriter.write(HttpStatus.METHOD_NOT_ALLOWED, ErrorCode.METHOD_NOT_ALLOWED,
                "This action isn't supported for that request.", request);
    }

    // ── 400 Malformed or unreadable body ───────────────────────
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiErrorResponse> handleUnreadableBody(
            HttpMessageNotReadableException ex, HttpServletRequest request) {
        log.warn("Malformed request body: {}", ex.getMessage());
        return errorWriter.write(HttpStatus.BAD_REQUEST, ErrorCode.INVALID_REQUEST,
                "The request body is missing or invalid. Check the fields and try again.", request);
    }

    // ── 400 Wrong value type (for example a non-numeric id) ────
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiErrorResponse> handleTypeMismatch(
            MethodArgumentTypeMismatchException ex, HttpServletRequest request) {
        log.warn("Argument type mismatch: {}", ex.getMessage());
        return errorWriter.write(HttpStatus.BAD_REQUEST, ErrorCode.INVALID_REQUEST,
                "One of the values in the request isn't valid. Check it and try again.", request);
    }

    // ── 400 Missing required query parameter ───────────────────
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ApiErrorResponse> handleMissingParameter(
            MissingServletRequestParameterException ex, HttpServletRequest request) {
        log.warn("Missing request parameter: {}", ex.getMessage());
        return errorWriter.write(HttpStatus.BAD_REQUEST, ErrorCode.INVALID_REQUEST,
                "A required value is missing from the request. Check it and try again.", request);
    }

    // ── 500 Anything else we didn't expect ─────────────────────
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiErrorResponse> handleGeneric(
            Exception ex, HttpServletRequest request) {
        log.error("Unexpected error: {}", ex.getMessage(), ex);
        ErrorDetails error = ErrorMessageCatalog.forException(ex);
        return errorWriter.write(HttpStatus.INTERNAL_SERVER_ERROR, error.code(), error.message(), request);
    }

    // ── 409 Scheduling or resource conflict ────────────────────
    @ExceptionHandler(ConflictException.class)
    public ResponseEntity<ApiErrorResponse> handleConflict(
            ConflictException ex, HttpServletRequest request) {
        log.warn("Conflict: {}", ex.getMessage());
        ErrorDetails error = ErrorMessageCatalog.forException(ex);
        return errorWriter.write(HttpStatus.CONFLICT, error.code(), error.message(),
                request, List.of(), ex.getContext());
    }

    // ── 422 Invoice not editable ───────────────────────────────
    @ExceptionHandler(InvoiceNotEditableException.class)
    public ResponseEntity<ApiErrorResponse> handleInvoiceNotEditable(
            InvoiceNotEditableException ex, HttpServletRequest request) {
        log.warn("Invoice not editable: {}", ex.getMessage());
        ErrorDetails error = ErrorMessageCatalog.forException(ex);
        return errorWriter.write(HttpStatus.UNPROCESSABLE_CONTENT, error.code(), error.message(), request);
    }

    // ── 422 Payment exceeds balance ────────────────────────────
    @ExceptionHandler(PaymentExceedsBalanceException.class)
    public ResponseEntity<ApiErrorResponse> handlePaymentExceedsBalance(
            PaymentExceedsBalanceException ex, HttpServletRequest request) {
        log.warn("Payment exceeds balance: {}", ex.getMessage());
        ErrorDetails error = ErrorMessageCatalog.forException(ex);
        return errorWriter.write(HttpStatus.UNPROCESSABLE_CONTENT, error.code(), error.message(),
                request, List.of(), ex.getContext());
    }

    // ── 400 Invalid status transition ─────────────────────────
    @ExceptionHandler(InvalidStatusTransitionException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidTransition(
            InvalidStatusTransitionException ex, HttpServletRequest request) {
        log.warn("Invalid status transition: {}", ex.getMessage());
        ErrorDetails error = ErrorMessageCatalog.forException(ex);
        return errorWriter.write(HttpStatus.BAD_REQUEST, error.code(), error.message(), request);
    }

    // ── 401 Not signed in ──────────────────────────────────────
    @ExceptionHandler(UnauthorizedException.class)
    public ResponseEntity<ApiErrorResponse> handleUnauthorized(
            UnauthorizedException ex, HttpServletRequest request) {
        log.warn("Unauthorized access: {}", ex.getMessage());
        ErrorDetails error = ErrorMessageCatalog.forException(ex);
        return errorWriter.write(HttpStatus.UNAUTHORIZED, error.code(), error.message(), request);
    }

    // Prefer messages written by the DTO; translate framework defaults.
    private String friendlyValidationMessage(FieldError fieldError) {
        String defaultMessage = fieldError.getDefaultMessage();
        if (defaultMessage != null && !defaultMessage.isBlank()
                && Character.isUpperCase(defaultMessage.charAt(0))) {
            return defaultMessage;
        }

        String label = fieldLabel(fieldError.getField());
        String code = fieldError.getCode();
        if (code == null) {
            return label + " isn't valid.";
        }
        return switch (code) {
            case "NotBlank", "NotEmpty", "NotNull" -> label + " is required.";
            case "Size" -> label + " is too long.";
            case "Min" -> label + " is too small.";
            case "Max" -> label + " is too large.";
            case "Email" -> "Enter a valid email address.";
            default -> label + " isn't valid.";
        };
    }

    private String fieldLabel(String field) {
        String spaced = field.replaceAll("([a-z0-9])([A-Z])", "$1 $2");
        String[] words = spaced.split(" ");
        StringBuilder label = new StringBuilder();

        for (int i = 0; i < words.length; i++) {
            String word = words[i];
            if (word.equalsIgnoreCase("id") && i > 0) {
                continue;
            }
            if (label.length() > 0) {
                label.append(' ');
            }
            label.append(Character.toUpperCase(word.charAt(0)))
                    .append(word.substring(1).toLowerCase());
        }
        return label.length() == 0 ? field : label.toString();
    }
}
