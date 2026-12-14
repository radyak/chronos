package net.fvogel.chronos.commons.security;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TestSecurityConfigTest {

    private static final String CLIENT_ID = "chronos-client";

    @Test
    void decoderAcceptsTokensOfItsOwnInstance() throws Exception {
        TestSecurityConfig config = new TestSecurityConfig();
        TestJwtGenerator generator = new TestJwtGenerator(config.jwtEncoder(), CLIENT_ID, "preferred_username");

        Jwt jwt = config.jwtDecoder().decode(generator.generateJWT("admin", Set.of("admin-role")));

        assertThat(jwt.getSubject()).isEqualTo("admin");
        assertThat(jwt.getClaimAsString("preferred_username")).isEqualTo("admin");
        assertThat(jwt.getClaimAsMap("resource_access")).isEqualTo(Map.of(CLIENT_ID, Map.of("roles", List.of("admin-role"))));
        assertThat(Duration.between(jwt.getIssuedAt(), jwt.getExpiresAt())).isEqualTo(TestJwtGenerator.VALIDITY);
    }

    @Test
    void decoderRejectsTokensOfAnotherInstance() throws Exception {
        TestJwtGenerator otherInstance = new TestJwtGenerator(new TestSecurityConfig().jwtEncoder(), CLIENT_ID, "preferred_username");
        JwtDecoder decoder = new TestSecurityConfig().jwtDecoder();

        String foreignToken = otherInstance.generateJWT("admin", Set.of("admin-role"));

        assertThatThrownBy(() -> decoder.decode(foreignToken)).isInstanceOf(BadJwtException.class);
    }
}
