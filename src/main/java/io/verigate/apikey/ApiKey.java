package io.verigate.apikey;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Set;

/** api_key row as a record — JdbcClient maps snake_case columns onto record components. */
public record ApiKey(long id, String tenantId, String tenantStatus, String name, String keyPrefix, String scopes,
                     int ratePerMinute, String status, LocalDate expiresAt, LocalDateTime createdAt,
                     LocalDateTime lastUsedAt) {

    public Set<String> scopeSet() {
        return new LinkedHashSet<>(Arrays.asList(scopes.split(",")));
    }
}
