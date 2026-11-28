package com.taskmanager.config;

import java.util.Base64;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class JwtSecretConfiguration {

    @Bean
    SecretKey jwtSecretKey(@Value("${security.jwt.secret}") String encodedSecret) {
        final byte[] keyBytes;
        try {
            keyBytes = Base64.getDecoder().decode(encodedSecret);
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException("JWT_SECRET must be valid Base64 containing at least 32 bytes.");
        }
        if (keyBytes.length < 32 || !Base64.getEncoder().encodeToString(keyBytes).equals(encodedSecret)) {
            throw new IllegalStateException("JWT_SECRET must be canonical Base64 containing at least 32 bytes.");
        }
        return new SecretKeySpec(keyBytes, "HmacSHA256");
    }
}
