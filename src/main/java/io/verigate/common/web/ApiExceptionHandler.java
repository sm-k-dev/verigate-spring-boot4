package io.verigate.common.web;

import io.verigate.common.ssrf.SsrfBlockedException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.List;

/**
 * REST 컨트롤러(/v1/** 와 /portal/api/**)의 RFC 9457 오류 응답 중 "우리가 만든" 예외를 담당한다.
 * Spring MVC가 던지는 표준 예외(검증·파라미터·JSON·404/405/415 ...)는 {@link FrameworkExceptionHandler}가 먼저 처리하고,
 * 여기는 그 나머지(업무 예외, SSRF, 권한, 서비스 계층 제약 위반, 예상 못 한 오류)를 맡는다.
 */
@RestControllerAdvice(annotations = RestController.class)
public class ApiExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(ApiException.class)
    ResponseEntity<ProblemDetail> handleApi(ApiException e, HttpServletRequest req) {
        return ResponseEntity.status(e.getStatus())
                .body(Problems.of(e.getStatus(), e.getErrorCode(), e.getMessage(), req.getRequestURI(), List.of()));
    }

    @ExceptionHandler(SsrfBlockedException.class)
    ResponseEntity<ProblemDetail> handleSsrf(SsrfBlockedException e, HttpServletRequest req) {
        return body(ErrorCode.SSRF_TARGET_BLOCKED, e.getMessage(), req);
    }

    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<ProblemDetail> handleDenied(AccessDeniedException e, HttpServletRequest req) {
        ErrorCode code = req.getRequestURI().startsWith("/v1/") ? ErrorCode.INSUFFICIENT_SCOPE : ErrorCode.FORBIDDEN;
        return body(code, code.defaultMessage(), req);
    }

    /** {@code @Validated} 서비스·컨트롤러의 제약 위반. */
    @ExceptionHandler(ConstraintViolationException.class)
    ResponseEntity<ProblemDetail> handleConstraint(ConstraintViolationException e, HttpServletRequest req) {
        List<Problems.FieldViolation> violations = e.getConstraintViolations().stream()
                .map(v -> new Problems.FieldViolation(lastNode(v.getPropertyPath().toString()), v.getMessage()))
                .toList();
        return ResponseEntity.status(ErrorCode.VALIDATION_FAILED.status())
                .body(Problems.of(ErrorCode.VALIDATION_FAILED.status(), ErrorCode.VALIDATION_FAILED,
                        FrameworkExceptionHandler.summary(violations), req.getRequestURI(), violations));
    }

    /** 예상하지 못한 오류. 예외 메시지는 응답에 싣지 않고(내부 정보 노출 방지) 로그에만 남긴다. */
    @ExceptionHandler(Exception.class)
    ResponseEntity<ProblemDetail> handleUnexpected(Exception e, HttpServletRequest req) {
        log.error("Unhandled error on {}", req.getRequestURI(), e);
        return body(ErrorCode.INTERNAL_ERROR, ErrorCode.INTERNAL_ERROR.defaultMessage(), req);
    }

    private ResponseEntity<ProblemDetail> body(ErrorCode code, String message, HttpServletRequest req) {
        return ResponseEntity.status(code.status()).body(Problems.of(code, message, req.getRequestURI()));
    }

    /** "scan.request.content" 같은 경로에서 마지막 이름만 취한다. */
    private static String lastNode(String propertyPath) {
        int dot = propertyPath.lastIndexOf('.');
        return dot < 0 ? propertyPath : propertyPath.substring(dot + 1);
    }
}
