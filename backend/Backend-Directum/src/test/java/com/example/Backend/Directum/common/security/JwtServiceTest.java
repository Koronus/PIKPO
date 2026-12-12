package com.example.Backend.Directum.common.security;

import com.example.Backend.Directum.common.config.AppProperties;
import com.example.Backend.Directum.common.domain.Role;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private JwtService jwtService;

    @BeforeEach
    void setUp() {
        jwtService = new JwtService(new AppProperties());
    }

    @Test
    void generatesAndParsesTokenRoundTrip() {
        UUID id = UUID.randomUUID();
        AuthenticatedUser user = new AuthenticatedUser(id, "hr@directum.ru", Role.HR);

        AuthenticatedUser parsed = jwtService.parse(jwtService.generate(user));

        assertThat(parsed.id()).isEqualTo(id);
        assertThat(parsed.email()).isEqualTo("hr@directum.ru");
        assertThat(parsed.role()).isEqualTo(Role.HR);
    }

    @Test
    void parsesManagerRole() {
        AuthenticatedUser user = new AuthenticatedUser(UUID.randomUUID(), "manager@directum.ru", Role.MANAGER);

        assertThat(jwtService.parse(jwtService.generate(user)).role()).isEqualTo(Role.MANAGER);
    }

    @Test
    void rejectsSecretShorterThan32Bytes() {
        AppProperties properties = new AppProperties();
        properties.getSecurity().setJwtSecret("too-short");

        assertThatThrownBy(() -> new JwtService(properties))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("32 bytes");
    }

    @Test
    void exposesConfiguredAccessTokenLifetime() {
        assertThat(jwtService.getAccessTokenMinutes()).isEqualTo(480);
    }
}
