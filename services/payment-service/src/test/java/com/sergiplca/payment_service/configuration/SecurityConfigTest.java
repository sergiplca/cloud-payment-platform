package com.sergiplca.payment_service.configuration;

import com.sergiplca.payment_service.integration.configuration.TestJwtSupport;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;

class SecurityConfigTest {

    private static final String SECRET = "super-secret-which-no-one-should-ever-know";

    @Test
    void givenSignedJwtWhenDecodingThenUserIdClaimRoundTrips() {

        var config = new SecurityConfig();
        ReflectionTestUtils.setField(config, "secret", SECRET);

        Jwt jwt = config.jwtDecoder().decode(TestJwtSupport.token(1L));
        Long userId = jwt.getClaim("userId");

        assertThat(userId).isEqualTo(1L);
    }
}