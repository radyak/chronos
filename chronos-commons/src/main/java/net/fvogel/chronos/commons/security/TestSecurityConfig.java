package net.fvogel.chronos.commons.security;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

/**
 * Provides a JWT en- and decoder for development and tests, so that a service trusts tokens it signs itself (see
 * {@link TestJwtGenerator}) instead of those of an OAuth server.
 * <p>
 * The key pair is generated on every start and never leaves memory, so a token is only valid for the instance that
 * issued it. {@link DevModeGuard} keeps these profiles out of production.
 */
@Configuration
@Profile({"test", "test-security"})
public class TestSecurityConfig {

    private static final int KEY_SIZE = 2048;

    private final RSAKey signingKey = generateSigningKey();

    @Bean
    JwtEncoder jwtEncoder() {
        return new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(signingKey)));
    }

    @Bean
    JwtDecoder jwtDecoder() throws JOSEException {
        return NimbusJwtDecoder.withPublicKey(signingKey.toRSAPublicKey()).build();
    }

    private static RSAKey generateSigningKey() {
        try {
            return new RSAKeyGenerator(KEY_SIZE).generate();
        } catch (JOSEException e) {
            throw new IllegalStateException("Could not generate the JWT signing key", e);
        }
    }
}
