package io.verigate.config;

import io.verigate.common.ssrf.SsrfGuard;
import io.verigate.common.ssrf.SsrfGuardInterceptor;
import io.verigate.common.tenant.TenantContextFilter;
import io.verigate.common.web.RequestIdFilter;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import jakarta.servlet.DispatcherType;

import java.net.http.HttpClient;
import java.util.EnumSet;

@Configuration
public class WebConfig {

    /** Boot registers springSecurityFilterChain at order -100 (spring.security.filter.order). */
    private static final int SECURITY_FILTER_ORDER = -100;

    /**
     * RequestIdFilter runs FIRST (before Spring Security) so that even security-filter errors carry a requestId.
     * Stage 1 equivalent: the first filter-mapping in web.xml (REQUEST + ERROR dispatches).
     */
    @Bean
    public FilterRegistrationBean<RequestIdFilter> requestIdFilterRegistration() {
        FilterRegistrationBean<RequestIdFilter> reg = new FilterRegistrationBean<>(new RequestIdFilter());
        reg.setOrder(Ordered.HIGHEST_PRECEDENCE);
        reg.addUrlPatterns("/*");
        reg.setDispatcherTypes(EnumSet.of(DispatcherType.REQUEST, DispatcherType.ERROR));
        return reg;
    }

    /** TenantContextFilter must run right AFTER Spring Security (stage 1: web.xml filter-mapping order). */
    @Bean
    public FilterRegistrationBean<TenantContextFilter> tenantContextFilterRegistration() {
        FilterRegistrationBean<TenantContextFilter> reg = new FilterRegistrationBean<>(new TenantContextFilter());
        reg.setOrder(SECURITY_FILTER_ORDER + 1);
        reg.addUrlPatterns("/*");
        return reg;
    }

    /**
     * RestClient for outbound probes. The SSRF check is an interceptor, so every request made with this client
     * is validated — callers cannot forget it (stage 1 called SsrfGuard by hand before HttpClient.send).
     */
    @Bean
    public RestClient probeRestClient(RestClient.Builder builder, SsrfGuard ssrfGuard, VerigateProperties props) {
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(props.probe().connectTimeout())
                .followRedirects(HttpClient.Redirect.NEVER) // a 302 to 169.254.169.254 must not be followed
                .build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(props.probe().readTimeout());
        return builder
                .requestFactory(factory)
                .requestInterceptor(new SsrfGuardInterceptor(ssrfGuard))
                .defaultHeader("User-Agent", "verigate-probe/2.0")
                .build();
    }
}
