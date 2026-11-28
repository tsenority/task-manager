package com.taskmanager.config;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class JwtSecretConfigurationTest {

    private final JwtSecretConfiguration secretConfiguration = new JwtSecretConfiguration();

    @Test
    void rejectsMalformedBase64SecretWithoutLeakingItsValue() {
        assertThatThrownBy(() -> secretConfiguration.jwtSecretKey("not-base64-secret"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("JWT_SECRET must be valid Base64 containing at least 32 bytes.")
                .hasMessageNotContaining("not-base64-secret");
    }

    @Test
    void rejectsBase64SecretShorterThanThirtyTwoBytes() {
        String shortSecret = Base64.getEncoder().encodeToString(new byte[31]);

        assertThatThrownBy(() -> secretConfiguration.jwtSecretKey(shortSecret))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("JWT_SECRET must be canonical Base64 containing at least 32 bytes.");
    }

    @Test
    void missingSecretPreventsConfigurationContextStartup() {
        new ApplicationContextRunner()
                .withUserConfiguration(JwtSecretConfiguration.class)
                .run(context -> assertThat(context.getStartupFailure()).isNotNull());
    }
}
