package com.example.clinic.exception.handler;

import com.example.clinic.config.RequestIdFilter;
import com.example.clinic.dto.response.ApiErrorResponse;
import com.example.clinic.exception.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Builds every API error response so MVC advice and security handlers return
 * exactly the same JSON shape.
 */
@RequiredArgsConstructor
@Component
public class ApiErrorWriter {

    private final ObjectMapper objectMapper;

    public ResponseEntity<ApiErrorResponse> write(
            HttpStatus status,
            ErrorCode code,
            String message,
            HttpServletRequest request) {

        return write(status, code, message, request, List.of(), Map.of());
    }

    public ResponseEntity<ApiErrorResponse> write(
            HttpStatus status,
            ErrorCode code,
            String message,
            HttpServletRequest request,
            List<ApiErrorResponse.FieldError> fieldErrors,
            Map<String, Object> context) {

        String path = request == null ? null : request.getRequestURI();
        String requestId = MDC.get(RequestIdFilter.MDC_KEY);
        if (requestId == null || requestId.isBlank()) {
            // Direct handler calls (for example in tests) have no filter.
            requestId = UUID.randomUUID().toString();
        }

        ApiErrorResponse body = ApiErrorResponse.of(
                status, code, message, path, requestId, fieldErrors, context);

        return ResponseEntity.status(status)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body);
    }

    /** Writes the same body directly, for Spring Security filter handlers. */
    public void writeTo(
            HttpServletResponse response,
            HttpStatus status,
            ErrorCode code,
            String message,
            HttpServletRequest request) throws IOException {

        ApiErrorResponse body = write(status, code, message, request).getBody();

        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        objectMapper.writeValue(response.getWriter(), body);
    }
}
