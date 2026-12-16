package io.verigate.api;

import io.verigate.account.AccountRepository;
import org.springframework.transaction.annotation.Transactional;
import io.verigate.common.security.VerigateUser;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import com.jayway.jsonpath.JsonPath;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

/** Full Boot context + real security filter chain (stage 1 needed @ContextHierarchy + manual addFilters). */
@SpringBootTest
@AutoConfigureMockMvc
class ApiSecurityIntegrationTest {

    private static final String DEMO_KEY = "vg_test_localdemo_0000000000000000";
    private static final String CI_KEY = DEMO_KEY + "_ci"; // secret:scan + domain:inspect only

    @Autowired
    MockMvc mvc;

    @Autowired
    AccountRepository accounts;

    private static RequestPostProcessor orgAdmin() {
        VerigateUser user = new VerigateUser(1, "jihoon.seo@acme-fintech.kr", null, "서지훈", "Lead",
                "ORG_ADMIN", "ten_9f8a2c4e", "acme-fintech-kr", "PRO", true);
        return authentication(UsernamePasswordAuthenticationToken.authenticated(user, null, user.getAuthorities()));
    }

    @Test
    void v1WithoutKeyIs401() throws Exception {
        mvc.perform(post("/v1/secret/scan").contentType(MediaType.APPLICATION_JSON).content("{\"content\":\"x\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("MISSING_API_KEY"));
    }

    @Test
    void v1WithUnknownKeyIs401() throws Exception {
        mvc.perform(post("/v1/secret/scan").header("X-API-Key", "vg_live_nope")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"content\":\"x\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_API_KEY"));
    }

    @Test
    void secretScanFindsAwsKey() throws Exception {
        mvc.perform(post("/v1/secret/scan").header("X-API-Key", DEMO_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"aws_key = AKIAIOSFODNN7EXAMPLE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.leaked").value(true))
                .andExpect(jsonPath("$.findings[0].type").value("AWS_ACCESS_KEY"));
    }

    @Test
    void missingScopeIs403() throws Exception {
        mvc.perform(post("/v1/reliability/probe").header("X-API-Key", CI_KEY)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"url\":\"https://example.com\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("INSUFFICIENT_SCOPE"));
    }

    @Test
    void internalTargetIs422() throws Exception {
        mvc.perform(post("/v1/domain/inspect").header("X-API-Key", DEMO_KEY)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"domain\":\"metadata.google.internal\"}"))
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.code").value("SSRF_TARGET_BLOCKED"));
    }

    @Test
    void portalRequiresLogin() throws Exception {
        mvc.perform(get("/portal")).andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/auth/login")); // Security 7: relative redirect (stage 1: absolute URL)
        mvc.perform(get("/portal/api/keys")).andExpect(status().isUnauthorized());
        mvc.perform(get("/")).andExpect(status().isOk()).andExpect(view().name("brand"));
    }

    @Test
    void adminRequiresPlatformOps() throws Exception {
        mvc.perform(get("/admin").with(orgAdmin())).andExpect(status().isForbidden());
    }

    @Test
    void issuedKeyWorksUntilRevoked() throws Exception {
        String body = mvc.perform(post("/portal/api/keys").with(orgAdmin()).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"it-key\",\"env\":\"live\",\"ratePerMinute\":60,\"scopes\":[\"secret:scan\"]}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String raw = JsonPath.read(body, "$.rawKey");
        Integer id = JsonPath.read(body, "$.key.id");

        mvc.perform(post("/v1/secret/scan").header("X-API-Key", raw)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"content\":\"clean\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.leaked").value(false));

        mvc.perform(post("/portal/api/keys/" + id + "/revoke").with(orgAdmin()).with(csrf()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("REVOKED"));

        mvc.perform(post("/v1/secret/scan").header("X-API-Key", raw)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"content\":\"clean\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("KEY_REVOKED"));
    }

    @Test
    @Transactional
    void orgAdminCannotRevokeAnotherTenantsKey() throws Exception {
        String otherTenantId = "ten_key_isolation_test";
        String otherOrgName = "key-isolation-test";
        accounts.insertTenant(otherTenantId, otherOrgName, "STARTER");

        VerigateUser otherAdmin = new VerigateUser(
                10001L, "admin@example.test", null, "Test Admin", "Admin",
                "ORG_ADMIN", otherTenantId, otherOrgName, "STARTER", true);
        RequestPostProcessor otherOrgLogin = authentication(
                UsernamePasswordAuthenticationToken.authenticated(
                        otherAdmin, null, otherAdmin.getAuthorities()));

        // 첫 번째 조직의 관리자가 테스트용 키를 발급한다.
        String body = mvc.perform(post("/portal/api/keys").with(orgAdmin()).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {"name":"isolation-test","env":"test",
                             "ratePerMinute":60,"scopes":["secret:scan"]}
                            """))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Number keyId = JsonPath.read(body, "$.key.id");
        String rawKey = JsonPath.read(body, "$.rawKey");

        // 두 번째 조직의 관리자가 폐기를 요청하면 404가 반환된다.
        mvc.perform(post("/portal/api/keys/{id}/revoke", keyId)
                        .with(otherOrgLogin).with(csrf()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("KEY_NOT_FOUND"));

        // 폐기 요청 이후에도 원래 조직의 키는 사용할 수 있다.
        mvc.perform(post("/v1/secret/scan").header("X-API-Key", rawKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"clean\"}"))
                .andExpect(status().isOk());
    }


    @Test
    void portalWritesRequireCsrf() throws Exception {
        mvc.perform(post("/portal/api/keys").with(orgAdmin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"env\":\"live\",\"ratePerMinute\":60,\"scopes\":[\"secret:scan\"]}"))
                .andExpect(status().isForbidden());
    }
}
