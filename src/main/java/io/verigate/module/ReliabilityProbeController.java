package io.verigate.module;

import io.verigate.common.web.ApiException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import java.net.URI;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Module 2 — API Reliability probe.
 * Uses the probeRestClient bean, whose SsrfGuardInterceptor validates every outgoing request (see WebConfig).
 */
@RestController
public class ReliabilityProbeController {

    public record ProbeRequest(@NotBlank String url) {
    }

    private final RestClient probeRestClient;

    public ReliabilityProbeController(RestClient probeRestClient) {
        this.probeRestClient = probeRestClient;
    }

    @PostMapping("/v1/reliability/probe")
    @PreAuthorize("hasAuthority('SCOPE_reliability:probe')")
    public Map<String, Object> probe(@Valid @RequestBody ProbeRequest req) {
        URI uri;
        try {
            uri = URI.create(req.url().trim());
        } catch (IllegalArgumentException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_URL", "URL 형식이 올바르지 않습니다.");
        }
        long start = System.nanoTime();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("url", uri.toString());
        try {
            int status = probeRestClient.head().uri(uri)
                    .exchange((request, response) -> response.getStatusCode().value());
            body.put("reachable", true);
            body.put("httpStatus", status);
        } catch (ResourceAccessException e) {
            body.put("reachable", false);
            body.put("error", e.getMostSpecificCause().getClass().getSimpleName());
        }
        body.put("latencyMs", Duration.ofNanos(System.nanoTime() - start).toMillis());
        return body;
    }
}
