package io.verigate.common.web;

import io.verigate.common.security.VerigateUser;
import io.verigate.config.VerigateProperties;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/** Adds the logged-in user (session strip) and the demo password (dev only) to every page model. */
@ControllerAdvice(annotations = Controller.class)
public class GlobalModelAdvice {

    private final VerigateProperties props;

    public GlobalModelAdvice(VerigateProperties props) {
        this.props = props;
    }

    @ModelAttribute("currentUser")
    public VerigateUser currentUser(@AuthenticationPrincipal Object principal) {
        return principal instanceof VerigateUser user ? user : null;
    }

    /** Context path for page JS (empty when deployed at "/"). */
    @ModelAttribute("ctx")
    public String ctx(HttpServletRequest request) {
        return request.getContextPath();
    }

    @ModelAttribute("demoPassword")
    public String demoPassword() {
        return props.demo() != null && props.demo().enabled() ? props.demo().password() : "";
    }
}
