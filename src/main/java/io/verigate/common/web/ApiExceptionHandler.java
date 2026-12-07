package io.verigate.common.web;

import io.verigate.common.ssrf.SsrfBlockedException;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.stream.Collectors;

/** RFC 9457 ProblemDetail responses for REST controllers (/v1/** and /portal/api/**). */
@RestControllerAdvice(annotations = RestController.class)
public class ApiExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(ApiException.class)
    ProblemDetail handleApi(ApiException e, HttpServletRequest req) {
        return Problems.of(e.getStatus(), e.getCode(), e.getMessage(), req.getRequestURI());
    }

    @ExceptionHandler(SsrfBlockedException.class)
    ProblemDetail handleSsrf(SsrfBlockedException e, HttpServletRequest req) {
        return Problems.of(HttpStatus.UNPROCESSABLE_CONTENT, "SSRF_TARGET_BLOCKED", e.getMessage(), req.getRequestURI());
    }

    @ExceptionHandler(AccessDeniedException.class)
    ProblemDetail handleDenied(AccessDeniedException e, HttpServletRequest req) {
        return req.getRequestURI().startsWith("/v1/")
                ? Problems.of(HttpStatus.FORBIDDEN, "INSUFFICIENT_SCOPE", "이 API Key에는 해당 모듈 스코프가 없습니다.", req.getRequestURI())
                : Problems.of(HttpStatus.FORBIDDEN, "FORBIDDEN", "권한이 없습니다.", req.getRequestURI());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ProblemDetail handleValidation(MethodArgumentNotValidException e, HttpServletRequest req) {
        String msg = e.getBindingResult().getFieldErrors().stream()
                .map(fe -> fe.getField() + ": " + fe.getDefaultMessage())
                .collect(Collectors.joining(", "));
        return Problems.of(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", msg, req.getRequestURI());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ProblemDetail handleUnreadable(HttpMessageNotReadableException e, HttpServletRequest req) {
        return Problems.of(HttpStatus.BAD_REQUEST, "MALFORMED_JSON", "요청 본문 JSON을 해석할 수 없습니다.", req.getRequestURI());
    }

    @ExceptionHandler(Exception.class)
    ProblemDetail handleUnexpected(Exception e, HttpServletRequest req) {
        log.error("Unhandled error on {}", req.getRequestURI(), e);
        return Problems.of(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", "서버 내부 오류가 발생했습니다.", req.getRequestURI());
    }
}
