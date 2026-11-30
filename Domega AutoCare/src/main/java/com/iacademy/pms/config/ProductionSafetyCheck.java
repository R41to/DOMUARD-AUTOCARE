package com.iacademy.pms.config;

import java.util.ArrayList;
import java.util.List;
import io.jsonwebtoken.io.Decoders;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationStartedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * With APP_PRODUCTION=true (set in the Dockerfile), refuse to start with settings that are only safe on a laptop.
 * Locally and in tests it does nothing.
 */
@Component
public class ProductionSafetyCheck {
    /** The classroom key in application.properties. Anyone who reads the repo can sign tokens with it. */
    public static final String CLASSROOM_SECRET = "aWFjYWRlbXktY2xhc3Nyb29tLW9ubHktbm90LWEtcHJvZHVjdGlvbi1rZXk=";

    private final boolean production;
    private final String secret;
    private final boolean demo;

    public ProductionSafetyCheck(@Value("${app.production:false}") boolean production,
                                 @Value("${spring.jwt.secret}") String secret,
                                 @Value("${app.demo.enabled:false}") boolean demo) {
        this.production = production;
        this.secret = secret;
        this.demo = demo;
    }

    @EventListener(ApplicationStartedEvent.class)
    public void check() {
        List<String> problems = problems(production, secret, demo);
        if (!problems.isEmpty()) {
            throw new IllegalStateException("Not safe to run in production: " + String.join("; ", problems));
        }
    }

    public static List<String> problems(boolean production, String secret, boolean demo) {
        List<String> problems = new ArrayList<>();
        if (!production) return problems;
        if (CLASSROOM_SECRET.equals(secret)) problems.add("set JWT_SECRET to your own key (openssl rand -base64 48)");
        else if (decodedLength(secret) < 32) problems.add("JWT_SECRET must decode to at least 32 bytes");
        if (demo) problems.add("set APP_DEMO_ENABLED=false (demo accounts use a public password)");
        return problems;
    }

    private static int decodedLength(String secret) {
        try { return Decoders.BASE64.decode(secret).length; } catch (RuntimeException e) { return 0; }
    }
}
