package io.verigate.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** 컨트롤러에 못 간 요청(404/405/415)이 실제 보안 필터 체인 뒤에서도 같은 오류 형식으로 나오는지 확인한다. */
@SpringBootTest
@AutoConfigureMockMvc
class ApiProtocolErrorIntegrationTest {

    private static final String DEMO_KEY = "vg_test_localdemo_0000000000000000";

    @Autowired
    MockMvc mvc;

    @Test
    void unknownApiPathIs404WithCode() throws Exception {
        mvc.perform(get("/v1/does-not-exist").header("X-API-Key", DEMO_KEY))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.instance").value("/v1/does-not-exist"));
    }

    @Test
    void wrongMethodIs405WithAllowHeader() throws Exception {
        mvc.perform(get("/v1/secret/scan").header("X-API-Key", DEMO_KEY))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"))
                .andExpect(header().string("Allow", "POST"));
    }

    @Test
    void wrongContentTypeIs415WithCode() throws Exception {
        mvc.perform(post("/v1/secret/scan").header("X-API-Key", DEMO_KEY)
                        .contentType(MediaType.TEXT_PLAIN).content("x"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.code").value("UNSUPPORTED_MEDIA_TYPE"));
    }
}
