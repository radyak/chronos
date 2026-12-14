package net.fvogel.chronos.commons.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;
import java.util.Set;

/**
 * Refuses to start a service with a profile that weakens security, unless the instance is explicitly marked as a
 * development or test instance with {@code app.dev-mode=true} (env {@code APP_DEV_MODE}).
 * <p>
 * These profiles and the beans they activate ship in every service jar, so that they stay usable for local
 * development. This guard keeps them from being switched on in production by accident: production never sets
 * {@code app.dev-mode}, while {@code mvn spring-boot:run} (root POM) and the test configurations do.
 */
@Component
public class DevModeGuard {

    /**
     * {@code no-security} opens all endpoints; {@code test} and {@code test-security} make a service trust tokens it
     * signs itself ({@link TestSecurityConfig}).
     */
    static final Set<String> INSECURE_PROFILES = Set.of("no-security", "test", "test-security");

    public DevModeGuard(Environment environment, @Value("${app.dev-mode:false}") boolean devMode) {
        List<String> insecureProfiles = Arrays.stream(environment.getActiveProfiles())
                .filter(INSECURE_PROFILES::contains)
                .sorted()
                .toList();
        if (!insecureProfiles.isEmpty() && !devMode) {
            throw new IllegalStateException("Profiles " + insecureProfiles + " weaken security and are only allowed "
                    + "on development and test instances. Set app.dev-mode=true (APP_DEV_MODE) on such an instance, "
                    + "never in production.");
        }
    }
}
