package io.verigate.common.web;

import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;

import org.slf4j.MDC;

import java.net.URI;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * RFC 9457 ProblemDetail 생성기. VERIGATE의 안정적인 오류 코드는 {@code code} 확장 속성(= {@code title})으로 나간다.
 * Stage 1(Framework)의 {@code ApiError}와 모양은 다르지만 {@code code} 값(= Framework의 {@code error})은 같다.
 */
public final class Problems {

    private Problems() {
    }

    /** 검증에 실패한 필드 하나. */
    public record FieldViolation(String field, String message) {
    }

    public static ProblemDetail of(ErrorCode code, String detail, String path) {
        return of(code.status(), code, detail, path, List.of());
    }

    public static ProblemDetail of(HttpStatusCode status, ErrorCode code, String detail, String path,
                                   List<FieldViolation> errors) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        return enrich(problem, code, path, errors);
    }

    /** 이미 만들어진 ProblemDetail(Spring이 만든 것 포함)에 VERIGATE 공통 속성을 채운다. */
    public static ProblemDetail enrich(ProblemDetail problem, ErrorCode code, String path,
                                       List<FieldViolation> errors) {
        problem.setType(URI.create("https://docs.verigate.io/errors/" + code.code().toLowerCase().replace('_', '-')));
        problem.setTitle(code.code());
        problem.setInstance(URI.create(path));
        problem.setProperty("code", code.code());
        problem.setProperty("timestamp", OffsetDateTime.now().toString());
        String requestId = MDC.get(RequestIdFilter.MDC_KEY);
        if (requestId != null) {
            problem.setProperty("requestId", requestId);
        }
        if (errors != null && !errors.isEmpty()) {
            problem.setProperty("errors", errors);
        }
        return problem;
    }
}
