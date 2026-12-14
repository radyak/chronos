package net.fvogel.chronos.commons.security;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DevModeGuardTest {

    @ParameterizedTest
    @ValueSource(strings = {"no-security", "test", "test-security"})
    void refusesInsecureProfileOutsideDevMode(String profile) {
        assertThatThrownBy(() -> new DevModeGuard(environmentWithProfiles("debug", profile), false))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining(profile)
                .hasMessageContaining("app.dev-mode");
    }

    @ParameterizedTest
    @ValueSource(strings = {"no-security", "test", "test-security"})
    void allowsInsecureProfileInDevMode(String profile) {
        assertThatCode(() -> new DevModeGuard(environmentWithProfiles(profile), true)).doesNotThrowAnyException();
    }

    @Test
    void allowsOtherProfilesOutsideDevMode() {
        assertThatCode(() -> new DevModeGuard(environmentWithProfiles("dev-security", "test-data", "debug"), false))
                .doesNotThrowAnyException();
    }

    @Test
    void allowsNoProfileOutsideDevMode() {
        assertThatCode(() -> new DevModeGuard(environmentWithProfiles(), false)).doesNotThrowAnyException();
    }

    private static MockEnvironment environmentWithProfiles(String... profiles) {
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles(profiles);
        return environment;
    }
}
