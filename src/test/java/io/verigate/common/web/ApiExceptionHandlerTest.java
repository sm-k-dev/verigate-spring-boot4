package io.verigate.common.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 공통 예외 처리기가 모든 오류를 같은 ProblemDetail 형식(code 확장 속성)으로 내려주는지 검증한다. */
class ApiExceptionHandlerTest {

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        mvc = MockMvcBuilders.standaloneSetup(new Probe())
                .setControllerAdvice(new FrameworkExceptionHandler(), new ApiExceptionHandler())
                .setValidator(validator)
                .build();
    }

    @Test
    void apiException_usesErrorCodeStatusAndName() throws Exception {
        mvc.perform(get("/t/api"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.code").value("KEY_NOT_FOUND"))
                .andExpect(jsonPath("$.title").value("KEY_NOT_FOUND"))
                .andExpect(jsonPath("$.instance").value("/t/api"))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    void apiException_canOverrideStatus() throws Exception {
        mvc.perform(get("/t/conflict"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("KEY_REVOKED"));
    }

    @Test
    void invalidBody_returnsFieldErrors() throws Exception {
        mvc.perform(post("/t/body").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\",\"email\":\"not-an-email\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors.length()").value(2))
                .andExpect(jsonPath("$.errors[?(@.field=='name')]").exists())
                .andExpect(jsonPath("$.errors[?(@.field=='email')]").exists());
    }

    @Test
    void malformedJson_returnsMalformedJson() throws Exception {
        mvc.perform(post("/t/body").contentType(MediaType.APPLICATION_JSON).content("{broken"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_JSON"));
    }

    @Test
    void missingParameter_returnsMissingParameter() throws Exception {
        mvc.perform(get("/t/param"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MISSING_PARAMETER"));
    }

    @Test
    void typeMismatch_returnsInvalidParameter() throws Exception {
        mvc.perform(get("/t/param").param("n", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"));
    }

    @Test
    void wrongContentType_isNot500() throws Exception {
        mvc.perform(post("/t/body").contentType(MediaType.TEXT_PLAIN).content("x"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.code").value("UNSUPPORTED_MEDIA_TYPE"));
    }

    @Test
    void unexpectedException_isHiddenBehindInternalError() throws Exception {
        mvc.perform(get("/t/boom"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(jsonPath("$.detail").value(Matchers.not(Matchers.containsString("secret-internal-detail"))));
    }

    record Body(@NotBlank String name, @Email String email) {}

    @RestController
    static class Probe {
        @GetMapping("/t/api")
        String api() {
            throw new ApiException(ErrorCode.KEY_NOT_FOUND, "없음");
        }

        @GetMapping("/t/conflict")
        String conflict() {
            throw new ApiException(ErrorCode.KEY_REVOKED, HttpStatus.CONFLICT, "폐기됨");
        }

        @PostMapping(path = "/t/body", consumes = MediaType.APPLICATION_JSON_VALUE)
        String body(@Valid @RequestBody Body b) {
            return "ok";
        }

        @GetMapping("/t/param")
        String param(@RequestParam int n) {
            return "ok";
        }

        @GetMapping("/t/boom")
        String boom() {
            throw new IllegalStateException("secret-internal-detail");
        }
    }
}
