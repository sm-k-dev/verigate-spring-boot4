package io.verigate.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

/** Type-safe binding of verigate.* (stage 1 used scattered @Value("${...}") strings). */
@ConfigurationProperties("verigate")
public record VerigateProperties(Demo demo, ApiKeys apiKeys, Probe probe) {

    /** Local demo personas and a known test API key. Never enable outside local development. */
    public record Demo(@DefaultValue("false") boolean enabled, String password, String apiKey) {
    }

    public record ApiKeys(@DefaultValue("90d") Duration validity) {
    }

    public record Probe(@DefaultValue("3s") Duration connectTimeout, @DefaultValue("5s") Duration readTimeout) {
    }
}
