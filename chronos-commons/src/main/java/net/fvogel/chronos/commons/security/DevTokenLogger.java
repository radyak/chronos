package net.fvogel.chronos.commons.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Profile;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.Set;

/**
 * Local development only: logs a user and an admin token at startup, to be used in manual requests (e.g.
 * {@code dev/requests/*.http}) against this instance.
 * <p>
 * Logging tokens is acceptable here, and only here, because they are signed with a key pair that exists only in this
 * instance's memory and expire after {@link TestJwtGenerator#VALIDITY}; {@link DevModeGuard} keeps the profile out of
 * production. Tests use the {@code test} profile and get no token logging.
 */
@Component
@Profile("test-security")
public class DevTokenLogger {

    private static final Logger logger = LoggerFactory.getLogger(DevTokenLogger.class);

    private final TestJwtGenerator jwtGenerator;
    private final String adminRole;

    public DevTokenLogger(TestJwtGenerator jwtGenerator, @Value("${app.auth.admin-role}") String adminRole) {
        this.jwtGenerator = jwtGenerator;
        this.adminRole = adminRole;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void logDevTokens() {
        logger.warn("DEVELOPMENT ONLY - tokens valid for this instance and {}:", TestJwtGenerator.VALIDITY);
        logger.warn("JWT for 'user' without roles: {}", jwtGenerator.generateJWT("user"));
        logger.warn("JWT for 'admin' with role '{}': {}", adminRole, jwtGenerator.generateJWT("admin", Set.of(adminRole)));
    }
}
