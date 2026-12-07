package io.verigate.common.audit;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

/** Append-only audit trail (API key issue/rotate/revoke, sign-up ...). */
@Service
public class AuditService {

    private final JdbcClient jdbc;

    public AuditService(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public void record(String tenantId, String actor, String action, String target) {
        jdbc.sql("INSERT INTO audit_log (tenant_id, actor, action, target) VALUES (:t, :a, :act, :target)")
                .param("t", tenantId).param("a", actor).param("act", action).param("target", target).update();
    }
}
