package com.taskmanager.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.taskmanager.entity.User;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;

class JwtTokenServiceTest {

    @Test
    void issuesHs256TokenWithExpectedIdentityAndFifteenMinuteClaims() {
        JwtEncoder encoder = org.mockito.Mockito.mock(JwtEncoder.class);
        Jwt encoded = org.mockito.Mockito.mock(Jwt.class);
        when(encoder.encode(any(JwtEncoderParameters.class))).thenReturn(encoded);
        when(encoded.getTokenValue()).thenReturn("signed-test-token");
        Instant now = Instant.parse("2026-11-28T22:00:00Z");
        JwtTokenService service = new JwtTokenService(
                encoder,
                Clock.fixed(now, ZoneOffset.UTC),
                "task-manager",
                "task-manager-api",
                900);
        User user = new User("alice", "alice@example.com", "hash");
        user.setId(42L);

        assertThat(service.issueToken(user)).isEqualTo("signed-test-token");

        ArgumentCaptor<JwtEncoderParameters> parameters = ArgumentCaptor.forClass(JwtEncoderParameters.class);
        verify(encoder).encode(parameters.capture());
        assertThat(parameters.getValue().getJwsHeader().getAlgorithm().getName()).isEqualTo("HS256");
        assertThat(parameters.getValue().getClaims().getClaimAsString("iss")).isEqualTo("task-manager");
        assertThat(parameters.getValue().getClaims().getAudience()).isEqualTo(List.of("task-manager-api"));
        assertThat(parameters.getValue().getClaims().getSubject()).isEqualTo("42");
        assertThat(parameters.getValue().getClaims().getIssuedAt()).isEqualTo(now);
        assertThat(parameters.getValue().getClaims().getExpiresAt()).isEqualTo(now.plusSeconds(900));
        assertThat(service.expiresInSeconds()).isEqualTo(900L);
    }

    @Test
    void rejectsNonPositiveTokenLifetime() {
        JwtEncoder encoder = org.mockito.Mockito.mock(JwtEncoder.class);

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> new JwtTokenService(
                        encoder,
                        Clock.systemUTC(),
                        "task-manager",
                        "task-manager-api",
                        0))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("JWT access token lifetime must be positive.");
    }
}
