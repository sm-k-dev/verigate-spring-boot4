package io.verigate.account;

import io.verigate.common.security.VerigateUser;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public class AccountRepository {

    private final JdbcClient jdbc;

    public AccountRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<VerigateUser> findLoginByEmail(String email) {
        return jdbc.sql("""
                SELECT a.id, a.email, a.password_hash, a.display_name, a.title, a.role, a.tenant_id,
                       t.org_name, t.plan, (a.enabled AND t.status = 'ACTIVE') AS active
                  FROM account a JOIN tenant t ON t.id = a.tenant_id
                 WHERE a.email = :email
                """)
                .param("email", email)
                .query((rs, n) -> new VerigateUser(rs.getLong("id"), rs.getString("email"), rs.getString("password_hash"),
                        rs.getString("display_name"), rs.getString("title"), rs.getString("role"),
                        rs.getString("tenant_id"), rs.getString("org_name"), rs.getString("plan"),
                        rs.getBoolean("active")))
                .optional();
    }

    public boolean existsByEmail(String email) {
        return jdbc.sql("SELECT COUNT(*) FROM account WHERE email = :email").param("email", email)
                .query(Long.class).single() > 0;
    }

    public boolean existsTenantByOrgName(String orgName) {
        return jdbc.sql("SELECT COUNT(*) FROM tenant WHERE org_name = :org").param("org", orgName)
                .query(Long.class).single() > 0;
    }

    public void insertTenant(String id, String orgName, String plan) {
        jdbc.sql("INSERT INTO tenant (id, org_name, plan) VALUES (:id, :org, :plan)")
                .param("id", id).param("org", orgName).param("plan", plan).update();
    }

    public void insertAccount(String tenantId, String email, String passwordHash, String displayName,
                              String title, String role) {
        jdbc.sql("""
                INSERT INTO account (tenant_id, email, password_hash, display_name, title, role)
                VALUES (:tenantId, :email, :hash, :name, :title, :role)
                """)
                .param("tenantId", tenantId).param("email", email).param("hash", passwordHash)
                .param("name", displayName).param("title", title).param("role", role).update();
    }
}
