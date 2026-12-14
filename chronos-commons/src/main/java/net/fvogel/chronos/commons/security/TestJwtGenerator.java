package net.fvogel.chronos.commons.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Set;

/**
 * Generates JWTs for development and tests, signed with the key pair of {@link TestSecurityConfig}.
 */
@Component
@Profile({"test", "test-security"})
public class TestJwtGenerator {

    /** Long enough for a working day of local development; the key pair is gone after a restart anyway. */
    static final Duration VALIDITY = Duration.ofHours(12);

    private final JwtEncoder jwtEncoder;
    private final String clientId;
    private final String principleAttribute;

    public TestJwtGenerator(
            JwtEncoder jwtEncoder,
            @Value("${app.auth.client-id}") String clientId,
            @Value("${app.auth.principle-attribute}") String principleAttribute
    ) {
        this.jwtEncoder = jwtEncoder;
        this.clientId = clientId;
        this.principleAttribute = principleAttribute;
    }

    public String generateJWT(String userName) {
        return generateJWT(userName, Set.of());
    }

    public String generateJWT(String userName, Set<String> roles) {
        var now = Instant.now();
        var claims = JwtClaimsSet.builder()
                .issuer("localhost")
                .subject(userName)
                .issuedAt(now)
                .expiresAt(now.plus(VALIDITY))
                .claim("resource_access", Map.of(clientId, Map.of("roles", roles)))
                .claim(principleAttribute, userName)
                .build();

        return jwtEncoder.encode(JwtEncoderParameters.from(claims)).getTokenValue();
    }

}
