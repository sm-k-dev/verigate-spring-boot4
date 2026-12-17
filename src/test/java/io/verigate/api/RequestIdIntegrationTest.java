package io.verigate.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.jayway.jsonpath.JsonPath;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** requestId가 보안 필터 구간 오류와 컨트롤러 구간 오류 모두에서 응답 헤더·본문에 같은 값으로 나오는지 확인한다. */
@SpringBootTest
@AutoConfigureMockMvc
class RequestIdIntegrationTest {

    private static final String DEMO_KEY = "vg_test_localdemo_0000000000000000";

    @Autowired
    MockMvc mvc;

    @Test
    void securityFilterErrorCarriesRequestId() throws Exception {
        // 키 없음 → 보안 필터 구간 오류. 같은 요청의 응답 헤더와 본문 값이 같아야 한다.
        MvcResult result = mvc.perform(get("/v1/secret/scan"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().exists("X-Request-Id"))
                .andReturn();
        String headerValue = result.getResponse().getHeader("X-Request-Id");
        String bodyValue = JsonPath.read(result.getResponse().getContentAsString(), "$.requestId");
        assertEquals(headerValue, bodyValue);
    }

    @Test
    void controllerErrorCarriesSameRequestIdAsHeader() throws Exception {
        mvc.perform(get("/v1/does-not-exist").header("X-API-Key", DEMO_KEY).header("X-Request-Id", "client-abc_123"))
                .andExpect(status().isNotFound())
                .andExpect(header().string("X-Request-Id", "client-abc_123"))
                .andExpect(jsonPath("$.requestId").value("client-abc_123"));
    }

    @Test
    void unsafeIncomingRequestIdIsReplaced() throws Exception {
        mvc.perform(get("/v1/secret/scan").header("X-Request-Id", "bad id\twith spaces"))
                .andExpect(jsonPath("$.requestId").value(Matchers.not("bad id\twith spaces")));
    }
}
