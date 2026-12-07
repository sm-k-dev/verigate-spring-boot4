package io.verigate.apikey;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/** JdbcClient (Spring 6.1+) replaces stage 1's MyBatis mapper. Every tenant-facing query takes tenantId. */
@Repository
public class ApiKeyRepository {

    private static final String SELECT = """
            SELECT k.id, k.tenant_id, t.status AS tenant_status, k.name, k.key_prefix, k.scopes, k.rate_per_minute,
                   k.status, k.expires_at, k.created_at, k.last_used_at
              FROM api_key k JOIN tenant t ON t.id = k.tenant_id
            """;

    private final JdbcClient jdbc;

    public ApiKeyRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public List<ApiKey> findAllByTenant(String tenantId) {
        return jdbc.sql(SELECT + " WHERE k.tenant_id = :tenantId ORDER BY k.id DESC")
                .param("tenantId", tenantId).query(ApiKey.class).list();
    }

    public Optional<ApiKey> findByTenantAndId(String tenantId, long id) {
        return jdbc.sql(SELECT + " WHERE k.tenant_id = :tenantId AND k.id = :id")
                .param("tenantId", tenantId).param("id", id).query(ApiKey.class).optional();
    }

    /** Used only by the API key filter (the key itself is the tenant credential). */
    public Optional<ApiKey> findByHash(String keyHash) {
        return jdbc.sql(SELECT + " WHERE k.key_hash = :hash").param("hash", keyHash).query(ApiKey.class).optional();
    }

    public long insert(String tenantId, String name, String keyPrefix, String keyHash, String scopes,
                       int ratePerMinute, LocalDate expiresAt) {
        KeyHolder keys = new GeneratedKeyHolder();
        jdbc.sql("""
                INSERT INTO api_key (tenant_id, name, key_prefix, key_hash, scopes, rate_per_minute, status, expires_at)
                VALUES (:tenantId, :name, :prefix, :hash, :scopes, :rate, 'ACTIVE', :expiresAt)
                """)
                .param("tenantId", tenantId).param("name", name).param("prefix", keyPrefix).param("hash", keyHash)
                .param("scopes", scopes).param("rate", ratePerMinute).param("expiresAt", expiresAt)
                .update(keys, "id");
        return keys.getKeyAs(Long.class);
    }

    public int revoke(String tenantId, long id) {
        return jdbc.sql("UPDATE api_key SET status = 'REVOKED' WHERE tenant_id = :tenantId AND id = :id")
                .param("tenantId", tenantId).param("id", id).update();
    }

    public int rotate(String tenantId, long id, String keyPrefix, String keyHash, LocalDate expiresAt) {
        return jdbc.sql("""
                UPDATE api_key SET key_prefix = :prefix, key_hash = :hash, expires_at = :expiresAt
                 WHERE tenant_id = :tenantId AND id = :id AND status = 'ACTIVE'
                """)
                .param("prefix", keyPrefix).param("hash", keyHash).param("expiresAt", expiresAt)
                .param("tenantId", tenantId).param("id", id).update();
    }

    public void touch(long id) {
        jdbc.sql("UPDATE api_key SET last_used_at = CURRENT_TIMESTAMP WHERE id = :id").param("id", id).update();
    }
}
