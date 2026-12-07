package io.verigate.common.web;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

import java.net.URI;
import java.time.OffsetDateTime;

/** RFC 9457 ProblemDetail factory with VERIGATE's stable machine-readable {@code code} extension. */
public final class Problems {

    private Problems() {
    }

    public static ProblemDetail of(HttpStatus status, String code, String detail, String path) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(URI.create("https://docs.verigate.io/errors/" + code.toLowerCase().replace('_', '-')));
        problem.setTitle(code);
        problem.setInstance(URI.create(path));
        problem.setProperty("code", code);
        problem.setProperty("timestamp", OffsetDateTime.now().toString());
        return problem;
    }
}
