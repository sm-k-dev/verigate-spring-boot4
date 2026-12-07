package io.verigate.account;

import io.verigate.apikey.ApiKeyService;
import io.verigate.config.VerigateProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Seeds the three demo personas and two known test API keys when verigate.demo.enabled=true.
 * An ApplicationRunner runs exactly once after startup (stage 1 needed SmartInitializingSingleton to dodge
 * the parent/child context double refresh event).
 */
@Component
public class DemoDataInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataInitializer.class);

    private final AccountRepository accounts;
    private final ApiKeyService apiKeyService;
    private final PasswordEncoder passwordEncoder;
    private final VerigateProperties props;

    public DemoDataInitializer(AccountRepository accounts, ApiKeyService apiKeyService,
                               PasswordEncoder passwordEncoder, VerigateProperties props) {
        this.accounts = accounts;
        this.apiKeyService = apiKeyService;
        this.passwordEncoder = passwordEncoder;
        this.props = props;
    }

    @Override
    public void run(ApplicationArguments args) {
        VerigateProperties.Demo demo = props.demo();
        if (demo == null || !demo.enabled() || accounts.existsTenantByOrgName("acme-fintech-kr")) {
            return;
        }
        String hash = passwordEncoder.encode(demo.password());
        accounts.insertTenant("ten_9f8a2c4e", "acme-fintech-kr", "PRO");
        accounts.insertTenant("ten_00000001", "verigate-platform", "ENTERPRISE");
        accounts.insertAccount("ten_9f8a2c4e", "jihoon.seo@acme-fintech.kr", hash, "서지훈",
                "Lead Security Platform Engineer", "ORG_ADMIN");
        accounts.insertAccount("ten_9f8a2c4e", "minsu.kim@acme-fintech.kr", hash, "김민수",
                "Backend API Developer", "DEVELOPER");
        accounts.insertAccount("ten_00000001", "ops@verigate.io", hash, "윤재호",
                "Platform SRE & Security Ops", "PLATFORM_OPS");
        apiKeyService.importRaw("ten_9f8a2c4e", "local-demo-key", demo.apiKey(), 120,
                List.of("domain:inspect", "reliability:probe", "secret:scan", "webhook:verify",
                        "sentinel:write", "security:eval"));
        apiKeyService.importRaw("ten_9f8a2c4e", "staging-ci-scanner", demo.apiKey() + "_ci", 30,
                List.of("secret:scan", "domain:inspect"));
        log.info("Demo data seeded: 3 accounts, 2 API keys (verigate.demo.enabled=true)");
    }
}
