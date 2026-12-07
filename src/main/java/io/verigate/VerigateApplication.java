package io.verigate;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Stage 2 single entry point. Replaces web.xml + ContextLoaderListener + DispatcherServlet +
 * RootConfig / PersistenceConfig / WebMvcConfig of stage 1 — one ApplicationContext, auto-configured.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class VerigateApplication {

    public static void main(String[] args) {
        SpringApplication.run(VerigateApplication.class, args);
    }
}
