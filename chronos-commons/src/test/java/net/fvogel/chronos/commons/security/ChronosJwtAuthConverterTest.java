package net.fvogel.chronos.commons.security;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ChronosJwtAuthConverterTest {

    private final ChronosJwtAuthConverter converter = new ChronosJwtAuthConverter("preferred_username", "chronos");

    private static Jwt createJwt(Map<String, Object> resourceAccess) {
        return Jwt.withTokenValue("token")
                .header("alg", "RS256")
                .subject("user-id-17")
                .claim("preferred_username", "hadrian")
                .claim("resource_access", resourceAccess)
                .build();
    }

    private static List<String> extractRoles(java.util.Collection<? extends GrantedAuthority> authorities) {
        return authorities.stream()
                .map(GrantedAuthority::getAuthority)
                .filter(authority -> authority.startsWith("ROLE_"))
                .toList();
    }

    @Test
    void readsUsernameAndClientRoles() {
        var token = converter.convert(createJwt(Map.of("chronos", Map.of("roles", List.of("admin")))));

        assertThat(token.getName()).isEqualTo("hadrian");
        assertThat(extractRoles(token.getAuthorities())).containsExactly("ROLE_admin");
    }

    @Test
    void clientWithoutRolesHasNoRoles() {
        var token = converter.convert(createJwt(Map.of("chronos", Map.of())));

        assertThat(extractRoles(token.getAuthorities())).isEmpty();
    }

    @Test
    void misshapedClaimsGiveNoRoles() {
        assertThat(extractRoles(converter.convert(createJwt(Map.of("chronos", "admin"))).getAuthorities())).isEmpty();
        assertThat(extractRoles(converter.convert(createJwt(Map.of("chronos", Map.of("roles", "admin")))).getAuthorities())).isEmpty();
    }

    @Test
    void blankPrincipleAttributeUsesSubject() {
        var subjectConverter = new ChronosJwtAuthConverter(" ", "chronos");

        assertThat(subjectConverter.convert(createJwt(Map.of())).getName()).isEqualTo("user-id-17");
    }
}
