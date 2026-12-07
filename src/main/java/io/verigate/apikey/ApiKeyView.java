package io.verigate.apikey;

import java.util.List;

/** What the portal JS renders (shape matches the prototype's apiKeys array). */
public record ApiKeyView(long id, String name, String prefix, List<String> scopes, String rate,
                         String status, String expires, String lastUsedAt) {

    static ApiKeyView from(ApiKey k) {
        return new ApiKeyView(k.id(), k.name(), k.keyPrefix(), List.copyOf(k.scopeSet()),
                k.ratePerMinute() + " req/m", k.status(),
                k.expiresAt() == null ? null : k.expiresAt().toString(),
                k.lastUsedAt() == null ? null : k.lastUsedAt().withNano(0).toString());
    }
}
