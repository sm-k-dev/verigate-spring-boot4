package io.verigate.common.security;

import io.verigate.common.web.ErrorCode;
import io.verigate.common.web.Problems;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** Writes RFC 9457 problem+json for failures inside the security filter chain (before MVC). */
@Component
public class ApiErrorWriter {

    private final JsonMapper jsonMapper; // Jackson 3 (tools.jackson.*), auto-configured by Boot 4

    public ApiErrorWriter(JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
    }

    public void write(HttpServletRequest request, HttpServletResponse response, ErrorCode code, String message)
            throws IOException {
        response.setStatus(code.status().value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        jsonMapper.writeValue(response.getOutputStream(), Problems.of(code, message, request.getRequestURI()));
    }
}
