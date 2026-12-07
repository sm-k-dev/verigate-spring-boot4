package io.verigate.common.ssrf;

import org.springframework.http.HttpRequest;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;

import java.io.IOException;

/** Validates the target of every outgoing RestClient request against {@link SsrfGuard}. */
public class SsrfGuardInterceptor implements ClientHttpRequestInterceptor {

    private final SsrfGuard ssrfGuard;

    public SsrfGuardInterceptor(SsrfGuard ssrfGuard) {
        this.ssrfGuard = ssrfGuard;
    }

    @Override
    public ClientHttpResponse intercept(HttpRequest request, byte[] body, ClientHttpRequestExecution execution)
            throws IOException {
        ssrfGuard.resolveUrl(request.getURI()); // throws SsrfBlockedException → 422
        return execution.execute(request, body);
    }
}
