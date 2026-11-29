package com.example.clinic.dto.response;

import com.example.clinic.exception.ErrorCode;
import org.springframework.http.HttpStatus;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * The single JSON shape returned for every API error.
 *
 * <p>{@code message} is the only text intended for the user. Technical
 * details (ids, stack traces) stay in the logs; {@code context} is limited to
 * safe values the UI can use for a next step, such as a remaining balance.</p>
 */
public record ApiErrorResponse(

        // Always false — an error response can never report success
        boolean success,

        // HTTP status code and its reason phrase
        int status,
        String error,

        // Stable code for client-side handling
        ErrorCode code,

        // Friendly, user-facing explanation
        String message,

        // Request path that failed
        String path,

        Instant timestamp,

        // Correlated with the request ID header and application logs
        String requestId,

        // Per-field validation problems, when applicable
        List<FieldError> fieldErrors,

        // Safe extra values for suggested actions, when applicable
        Map<String, Object> context
) {

    public record FieldError(String field, String message) {}

    public ApiErrorResponse {
        success = false;
    }

    /** Standard factory — no field errors or extra context. */
    public static ApiErrorResponse of(
            HttpStatus status,
            ErrorCode code,
            String message,
            String path,
            String requestId) {

        return of(status, code, message, path, requestId, List.of(), Map.of());
    }

    /** Factory for errors that need field details or safe context values. */
    public static ApiErrorResponse of(
            HttpStatus status,
            ErrorCode code,
            String message,
            String path,
            String requestId,
            List<FieldError> fieldErrors,
            Map<String, Object> context) {

        return new ApiErrorResponse(
                false,
                status.value(),
                status.getReasonPhrase(),
                code,
                message,
                path,
                Instant.now(),
                requestId,
                fieldErrors == null ? List.of() : fieldErrors,
                context == null ? Map.of() : context
        );
    }
}
