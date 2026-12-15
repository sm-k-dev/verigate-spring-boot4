package io.verigate.account;

import io.verigate.apikey.ApiKeyService;
import io.verigate.apikey.IssuedKey;
import io.verigate.common.audit.AuditAction;
import io.verigate.common.audit.AuditService;
import io.verigate.common.web.ApiException;
import io.verigate.common.web.ErrorCode;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;

/** Sign-up = new tenant + ORG_ADMIN account + starter API key, in ONE transaction. */
@Service
public class SignupService {

    public static final List<String> STARTER_SCOPES =
            List.of("domain:inspect", "reliability:probe", "secret:scan", "webhook:verify");

    private final AccountRepository accounts;
    private final ApiKeyService apiKeyService;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;
    private final SecureRandom random = new SecureRandom();

    public SignupService(AccountRepository accounts, ApiKeyService apiKeyService,
                         PasswordEncoder passwordEncoder, AuditService auditService) {
        this.accounts = accounts;
        this.apiKeyService = apiKeyService;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
    }

    public record SignupResult(String tenantId, String email, IssuedKey starterKey) {
    }

    @Transactional
    public SignupResult signup(SignupForm form) {
        String email = form.email().trim().toLowerCase(Locale.ROOT);
        if (accounts.existsByEmail(email)) {
            throw new ApiException(ErrorCode.EMAIL_TAKEN, "이미 가입된 이메일입니다.");
        }
        if (accounts.existsTenantByOrgName(form.orgName())) {
            throw new ApiException(ErrorCode.ORG_TAKEN, "이미 사용 중인 조직 이름입니다.");
        }
        byte[] id = new byte[4];
        random.nextBytes(id);
        String tenantId = "ten_" + HexFormat.of().formatHex(id);

        accounts.insertTenant(tenantId, form.orgName(), "STARTER");
        accounts.insertAccount(tenantId, email, passwordEncoder.encode(form.password()),
                form.displayName().trim(), "Workspace Owner", "ORG_ADMIN");
        IssuedKey starter = apiKeyService.issue(tenantId, email, form.orgName() + "-starter-key", "live", 60, STARTER_SCOPES);
        auditService.record(tenantId, email, AuditAction.SIGNUP, form.orgName());
        return new SignupResult(tenantId, email, starter);
    }
}
