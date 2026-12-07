package io.verigate.common.tenant;

/**
 * Current tenant, bound with a {@link ScopedValue} (final in Java 25, JEP 506).
 *
 * <p>Stage 1 used {@code ThreadLocal} + {@code finally clear()}. A ScopedValue is bound only for the dynamic
 * extent of {@code ScopedValue.where(...).call(...)} — it cannot leak to the next request on a pooled thread,
 * and it is cheap with virtual threads (spring.threads.virtual.enabled=true).
 */
public final class TenantContext {

    static final ScopedValue<String> CURRENT = ScopedValue.newInstance();

    private TenantContext() {
    }

    /** @throws IllegalStateException when no tenant is bound — never fall back to "all tenants". */
    public static String require() {
        if (!CURRENT.isBound()) {
            throw new IllegalStateException("No tenant bound to the current request");
        }
        return CURRENT.get();
    }

    public static String getOrNull() {
        return CURRENT.isBound() ? CURRENT.get() : null;
    }
}
