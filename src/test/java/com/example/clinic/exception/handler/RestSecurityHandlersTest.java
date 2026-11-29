package com.example.clinic.exception.handler;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/** Checks that filter-level 401/403 responses use the same JSON contract. */
class RestSecurityHandlersTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void authenticationEntryPointWritesStandardBody() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/patients");
        MockHttpServletResponse response = new MockHttpServletResponse();

        new RestAuthenticationEntryPoint(new ApiErrorWriter(objectMapper))
                .commence(request, response,
                        new InsufficientAuthenticationException("No token supplied"));

        assertEquals(401, response.getStatus());
        JsonNode body = objectMapper.readTree(response.getContentAsString());

        assertFalse(body.get("success").asBoolean());
        assertEquals(401, body.get("status").asInt());
        assertEquals("UNAUTHENTICATED", body.get("code").asText());
        assertEquals("Your session has expired. Please sign in again.",
                body.get("message").asText());
        assertEquals("/api/v1/patients", body.get("path").asText());
        assertFalse(body.get("requestId").asText().isBlank());
    }

    @Test
    void accessDeniedHandlerWritesStandardBody() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/admin");
        MockHttpServletResponse response = new MockHttpServletResponse();

        new RestAccessDeniedHandler(new ApiErrorWriter(objectMapper))
                .handle(request, response, new AccessDeniedException("Denied"));

        assertEquals(403, response.getStatus());
        JsonNode body = objectMapper.readTree(response.getContentAsString());

        assertFalse(body.get("success").asBoolean());
        assertEquals(403, body.get("status").asInt());
        assertEquals("FORBIDDEN", body.get("code").asText());
        assertEquals("You don't have access to perform this action.",
                body.get("message").asText());
        assertEquals("/api/v1/admin", body.get("path").asText());
    }
}
