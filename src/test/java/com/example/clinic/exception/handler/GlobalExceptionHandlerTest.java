package com.example.clinic.exception.handler;

import com.example.clinic.config.RequestIdFilter;
import com.example.clinic.dto.request.PatientRequest;
import com.example.clinic.exception.ConflictException;
import com.example.clinic.exception.InvoiceNotEditableException;
import com.example.clinic.exception.PaymentExceedsBalanceException;
import com.example.clinic.exception.ResourceNotFoundException;
import com.example.clinic.exception.UnauthorizedException;
import jakarta.validation.Valid;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.authorization.AuthorizationDeniedException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Verifies the error contract without starting Spring, security, or the
 * database. A small throwing controller drives every handler directly.
 */
class GlobalExceptionHandlerTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() throws Exception {
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();

        mockMvc = MockMvcBuilders.standaloneSetup(new ThrowingController())
                .setControllerAdvice(new GlobalExceptionHandler(new ApiErrorWriter(objectMapper)))
                .setValidator(validator)
                .addFilters(new RequestIdFilter())
                .build();
    }

    @Test
    void validationReturnsFieldErrorsAndFriendlyMessage() throws Exception {
        JsonNode body = read(post("/test/validation")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"firstName\":\"\",\"lastName\":\"\",\"email\":\"bad\"}"));

        assertCommon(body, 400, "VALIDATION_FAILED");
        assertEquals("Please check the highlighted fields and try again.",
                body.get("message").asText());
        assertTrue(body.get("fieldErrors").isArray());
        assertTrue(body.get("fieldErrors").size() >= 2);

        String fields = body.get("fieldErrors").toString();
        assertTrue(fields.contains("firstName"));
        assertTrue(fields.contains("First name is required"));
    }

    @Test
    void notFoundHidesIdsAndKeepsRequestId() throws Exception {
        MvcResult result = mockMvc.perform(get("/test/not-found")).andReturn();

        assertEquals(404, result.getResponse().getStatus());
        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());

        assertCommon(body, 404, "PATIENT_NOT_FOUND");
        assertEquals("We couldn't find that patient.", body.get("message").asText());
        assertEquals("/test/not-found", body.get("path").asText());
        assertFalse(body.get("message").asText().contains("42"));
        assertEquals(result.getResponse().getHeader(RequestIdFilter.HEADER_NAME),
                body.get("requestId").asText());
    }

    @Test
    void expiredSessionMessage() throws Exception {
        JsonNode body = read(get("/test/unauthorized"));

        assertCommon(body, 401, "UNAUTHENTICATED");
        assertEquals("Your session has expired. Please sign in again.",
                body.get("message").asText());
        assertFalse(body.get("message").asText().contains("bob"));
    }

    @Test
    void forbiddenMessage() throws Exception {
        JsonNode body = read(get("/test/forbidden"));

        assertCommon(body, 403, "FORBIDDEN");
        assertEquals("You don't have access to perform this action.",
                body.get("message").asText());
    }

    @Test
    void conflictIncludesSafeContextOnly() throws Exception {
        JsonNode body = read(get("/test/conflict"));

        assertCommon(body, 409, "SCHEDULE_CONFLICT");
        assertEquals("That time slot is already booked. Please choose another time.",
                body.get("message").asText());
        assertEquals("2026-01-01T10:00", body.get("context").get("conflictingStart").asText());
        assertFalse(body.get("message").asText().contains("doctorId"));
        assertFalse(body.get("message").asText().contains("7"));
    }

    @Test
    void paymentFailureReturnsBalanceContext() throws Exception {
        JsonNode body = read(get("/test/payment"));

        assertCommon(body, 422, "PAYMENT_EXCEEDS_BALANCE");
        assertEquals("That payment is more than the remaining balance.",
                body.get("message").asText());
        assertEquals(100, body.get("context").get("balanceDue").asInt());
        assertFalse(body.get("message").asText().contains("invoiceId"));
    }

    @Test
    void invoiceNotEditableReturns422() throws Exception {
        JsonNode body = read(get("/test/invoice"));

        assertCommon(body, 422, "INVOICE_NOT_EDITABLE");
        assertEquals("This invoice can't be changed in its current status.",
                body.get("message").asText());
    }

    @Test
    void unexpectedErrorHidesTechnicalDetails() throws Exception {
        JsonNode body = read(get("/test/error"));

        assertCommon(body, 500, "INTERNAL_ERROR");
        assertEquals("Something went wrong. Please try again.", body.get("message").asText());
        assertFalse(body.get("message").asText().contains("bob"));
        assertFalse(body.get("message").asText().contains("secret"));
        assertFalse(body.get("message").asText().contains("123"));
    }

    @Test
    void wrongMethodReturns405() throws Exception {
        JsonNode body = read(post("/test/ok"));

        assertCommon(body, 405, "METHOD_NOT_ALLOWED");
        assertEquals("This action isn't supported for that request.",
                body.get("message").asText());
    }

    @Test
    void malformedJsonReturns400() throws Exception {
        JsonNode body = read(post("/test/validation")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{"));

        assertCommon(body, 400, "INVALID_REQUEST");
        assertEquals("The request body is missing or invalid. Check the fields and try again.",
                body.get("message").asText());
    }

    @Test
    void suppliedRequestIdIsReusedInBody() throws Exception {
        MvcResult result = mockMvc.perform(get("/test/not-found")
                .header(RequestIdFilter.HEADER_NAME, "client-request-42"))
                .andReturn();

        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        assertEquals("client-request-42", result.getResponse().getHeader(RequestIdFilter.HEADER_NAME));
        assertEquals("client-request-42", body.get("requestId").asText());
    }

    private JsonNode read(MockHttpServletRequestBuilder requestBuilder) throws Exception {
        MvcResult result = mockMvc.perform(requestBuilder).andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private void assertCommon(JsonNode body, int status, String code) {
        assertFalse(body.get("success").asBoolean());
        assertEquals(status, body.get("status").asInt());
        assertNotNull(body.get("error"));
        assertFalse(body.get("error").asText().isBlank());
        assertEquals(code, body.get("code").asText());
        assertFalse(body.get("message").asText().isBlank());
        assertNotNull(body.get("timestamp"));
        assertFalse(body.get("requestId").asText().isBlank());
        assertTrue(body.get("fieldErrors").isArray());
        assertTrue(body.get("context").isObject());
    }

    @RestController
    static class ThrowingController {

        @PostMapping("/test/validation")
        void validation(@Valid @RequestBody PatientRequest request) {
        }

        @GetMapping("/test/not-found")
        void notFound() {
            throw new ResourceNotFoundException("Patient not found with id: 42");
        }

        @GetMapping("/test/unauthorized")
        void unauthorized() {
            throw new UnauthorizedException("Token expired for user bob");
        }

        @GetMapping("/test/forbidden")
        void forbidden() {
            throw new AuthorizationDeniedException("Access denied for user bob");
        }

        @GetMapping("/test/conflict")
        void conflict() {
            throw new ConflictException(
                    "Doctor already has an appointment from 2026-01-01T10:00 to 10:30 for doctorId 7",
                    Map.of(
                            "conflictingStart", "2026-01-01T10:00",
                            "conflictingEnd", "2026-01-01T10:30"));
        }

        @GetMapping("/test/payment")
        void payment() {
            throw new PaymentExceedsBalanceException(
                    "Payment amount 900 exceeds balance due of 100 for invoiceId 55",
                    Map.of("balanceDue", 100));
        }

        @GetMapping("/test/invoice")
        void invoice() {
            throw new InvoiceNotEditableException("Invoice 55 cannot be edited");
        }

        @GetMapping("/test/error")
        void error() {
            throw new IllegalStateException(
                    "connection failed user=bob password=secret id=123");
        }

        @GetMapping("/test/ok")
        String ok() {
            return "ok";
        }
    }
}
