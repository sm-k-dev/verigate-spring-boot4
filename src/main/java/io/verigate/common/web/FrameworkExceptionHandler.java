package io.verigate.common.web;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Spring MVC가 던지는 표준 예외(검증 실패, 파라미터, JSON, 404/405/415/406 ...)를 VERIGATE 형식의 ProblemDetail로 바꾼다.
 *
 * <p>Stage 1(Framework)에서는 이 처리를 {@code ApiExceptionHandler}와 {@code ApiProtocolExceptionHandler}에 직접 썼지만,
 * Boot에서는 {@link ResponseEntityExceptionHandler}가 표준 예외를 이미 ProblemDetail로 만들어 주므로 우리는
 * {@link #handleExceptionInternal}에서 {@code code}·{@code timestamp}·{@code errors} 같은 공통 속성만 덧붙인다.
 *
 * <p>순서를 가장 앞에 둔 이유: {@code ApiExceptionHandler}의 마지막 안전망({@code Exception})이 이 표준 4xx를
 * 500으로 바꿔 버리지 않게 하려는 것이다.
 */
@ControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class FrameworkExceptionHandler extends ResponseEntityExceptionHandler {

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception ex, Object body, HttpHeaders headers,
                                                             HttpStatusCode statusCode, WebRequest request) {
        // ProblemDetail은 부모가 이 메서드 안에서 만든다(우리가 들어올 때 body는 아직 비어 있다). 만든 뒤에 공통 속성을 덧붙인다.
        ResponseEntity<Object> response = super.handleExceptionInternal(ex, body, headers, statusCode, request);
        if (response != null && response.getBody() instanceof ProblemDetail problem
                && request instanceof ServletWebRequest swr) {
            HttpServletRequest req = swr.getRequest();
            List<Problems.FieldViolation> violations = violationsOf(ex);
            if (!violations.isEmpty()) {
                problem.setDetail(summary(violations));
            }
            Problems.enrich(problem, codeOf(ex, statusCode), req.getRequestURI(), violations);
        }
        return response;
    }

    private static ErrorCode codeOf(Exception ex, HttpStatusCode status) {
        return switch (ex) {
            case MethodArgumentNotValidException e -> ErrorCode.VALIDATION_FAILED;
            case HandlerMethodValidationException e -> ErrorCode.VALIDATION_FAILED;
            case HttpMessageNotReadableException e -> ErrorCode.MALFORMED_JSON;
            case MissingServletRequestParameterException e -> ErrorCode.MISSING_PARAMETER;
            case MethodArgumentTypeMismatchException e -> ErrorCode.INVALID_PARAMETER;
            case HttpRequestMethodNotSupportedException e -> ErrorCode.METHOD_NOT_ALLOWED;
            case HttpMediaTypeNotSupportedException e -> ErrorCode.UNSUPPORTED_MEDIA_TYPE;
            case HttpMediaTypeNotAcceptableException e -> ErrorCode.NOT_ACCEPTABLE;
            case NoResourceFoundException e -> ErrorCode.NOT_FOUND;
            case NoHandlerFoundException e -> ErrorCode.NOT_FOUND;
            default -> status.is5xxServerError() ? ErrorCode.INTERNAL_ERROR : ErrorCode.VALIDATION_FAILED;
        };
    }

    private static List<Problems.FieldViolation> violationsOf(Exception ex) {
        if (ex instanceof MethodArgumentNotValidException e) {
            return e.getBindingResult().getFieldErrors().stream()
                    .map(fe -> new Problems.FieldViolation(fe.getField(), fe.getDefaultMessage()))
                    .toList();
        }
        if (ex instanceof HandlerMethodValidationException e) {
            return e.getParameterValidationResults().stream()
                    .flatMap(result -> {
                        String name = result.getMethodParameter().getParameterName();
                        return result.getResolvableErrors().stream()
                                .map(err -> new Problems.FieldViolation(name, err.getDefaultMessage()));
                    })
                    .toList();
        }
        return List.of();
    }

    /** "field: message, ..." 한 줄 요약. 위반이 없으면 기본 문구. */
    static String summary(List<Problems.FieldViolation> violations) {
        String s = violations.stream().map(v -> v.field() + ": " + v.message()).collect(Collectors.joining(", "));
        return s.isEmpty() ? ErrorCode.VALIDATION_FAILED.defaultMessage() : s;
    }
}
