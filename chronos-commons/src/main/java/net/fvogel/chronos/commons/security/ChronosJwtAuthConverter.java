package net.fvogel.chronos.commons.security;

import org.jspecify.annotations.NonNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.Collection;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Chronos Standard JWT Converter.
 * <p>
 * Converts a JWT with an expected structure for user principles and roles.
 * Besides standard claims like exp, iss etc. it expects this custom structure:
 * {
 * ...
 * "resource_access": {
 * "${app.auth.client-id}": {
 * "roles": [
 * "app-roles" <- This is where backends expect their respective role(s)
 * ]
 * },
 * ...
 * },
 * "${app.auth.principle-attribute}": "my User name",
 * ...
 * }
 */
@Component
public class ChronosJwtAuthConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    private static final Logger logger = LoggerFactory.getLogger(ChronosJwtAuthConverter.class);

    private final JwtGrantedAuthoritiesConverter jwtGrantedAuthoritiesConverter =
            new JwtGrantedAuthoritiesConverter();
    private final String principleClaimName;
    private final String clientId;

    /**
     * @param principleAttribute The claim holding the username; if blank (e.g. in services without protected paths),
     *                           the standard {@code sub} claim
     * @param clientId           The key under {@code resource_access} that holds this application's roles
     */
    public ChronosJwtAuthConverter(
            @Value("${app.auth.principle-attribute}") String principleAttribute,
            @Value("${app.auth.client-id}") String clientId
    ) {
        this.principleClaimName = StringUtils.hasText(principleAttribute) ? principleAttribute : JwtClaimNames.SUB;
        this.clientId = clientId;
    }

    @Override
    public AbstractAuthenticationToken convert(@NonNull Jwt jwt) {
        Collection<GrantedAuthority> authorities = Stream.concat(
                jwtGrantedAuthoritiesConverter.convert(jwt).stream(),
                extractResourceRoles(jwt).stream()
        ).collect(Collectors.toSet());

        return new JwtAuthenticationToken(
                jwt,
                authorities,
                jwt.getClaimAsString(principleClaimName)
        );
    }

    private Collection<? extends GrantedAuthority> extractResourceRoles(Jwt jwt) {
        // The token is signed, but its claims are still read defensively: a missing or misshaped claim means no roles.
        if (!(jwt.getClaims().get("resource_access") instanceof Map<?, ?> resourceAccess)) {
            logger.debug("Claim 'resource_access' not present; not authorized");
            return Set.of();
        }
        if (!(resourceAccess.get(clientId) instanceof Map<?, ?> resource)) {
            logger.debug("Client ID '{}' not present in 'resource_access'; not authorized", clientId);
            return Set.of();
        }
        if (!(resource.get("roles") instanceof Collection<?> roles)) {
            logger.debug("No roles for client ID '{}' in 'resource_access'; not authorized", clientId);
            return Set.of();
        }
        return roles.stream()
                .filter(String.class::isInstance)
                .map(role -> new SimpleGrantedAuthority("ROLE_" + role))
                .collect(Collectors.toSet());
    }
}
