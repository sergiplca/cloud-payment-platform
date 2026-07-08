package com.sergiplca.api_gateway.service;

import com.sergiplca.api_gateway.configuration.OpsClientProperties;
import com.sergiplca.api_gateway.configuration.TokenProperties;
import com.sergiplca.api_gateway.exception.InvalidClientException;
import com.sergiplca.api_gateway.exception.NotFoundException;
import com.sergiplca.api_gateway.model.dto.token.TokenResponseDto;
import com.sergiplca.api_gateway.repository.UserRepository;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.nio.charset.StandardCharsets;
import java.util.Optional;

import static com.sergiplca.api_gateway.fixtures.TokenFixtures.getClientCredentialsTokenRequestDto;
import static com.sergiplca.api_gateway.fixtures.TokenFixtures.getTokenRequestDto;
import static com.sergiplca.api_gateway.fixtures.UserFixtures.getUser;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TokenServiceTest {

    private final String SECRET = "my-super-secret-key-that-is-long-enough-123456";
    private final long EXPIRATION = 3600000;
    private final String OPS_CLIENT_ID = "payment-ops-mcp-server";
    private final String OPS_CLIENT_SECRET = "ops-client-secret";
    private final String OPS_SCOPE = "ops:read";
    private final long OPS_EXPIRATION = 60000;

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    private TokenService tokenService;

    @BeforeEach
    void setUp() {

        var tokenProperties = new TokenProperties();
        tokenProperties.setSecret(SECRET);
        tokenProperties.setExpiration(EXPIRATION);

        var opsClientProperties = new OpsClientProperties();
        opsClientProperties.setId(OPS_CLIENT_ID);
        opsClientProperties.setSecret(OPS_CLIENT_SECRET);
        opsClientProperties.setScope(OPS_SCOPE);
        opsClientProperties.setExpiration(OPS_EXPIRATION);

        tokenService = new TokenService(tokenProperties, opsClientProperties, userRepository, passwordEncoder);
    }

    @Test
    void givenValidCredentialsWhenCreateTokenThenTokenIsCorrectlyReturned() {

        var request = getTokenRequestDto("armin", "1234");
        var user = getUser(1L, "armin", "hashed-1234");

        when(userRepository.findByUsername("armin")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("1234", "hashed-1234")).thenReturn(true);

        TokenResponseDto response = tokenService.createToken(request);

        var claims = Jwts.parser()
            .verifyWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)))
            .build()
            .parseSignedClaims(response.getAccessToken())
            .getPayload();

        assertNotNull(response);
        assertThat(response.getAccessToken()).isNotBlank();
        assertThat(response.getTokenType()).isEqualTo("Bearer");
        assertThat(response.getExpiresIn()).isEqualTo(EXPIRATION);

        assertThat(claims.getSubject()).isEqualTo("armin");
        assertThat(claims.get("roles")).isNotNull();
        assertThat(claims.getExpiration()).isAfter(claims.getIssuedAt());
    }

    @Test
    void givenUnknownUsernameWhenCreateTokenThenNotFoundExceptionIsThrown() {

        var request = getTokenRequestDto("unknown", "1234");

        when(userRepository.findByUsername("unknown")).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> tokenService.createToken(request));
    }

    @Test
    void givenWrongPasswordWhenCreateTokenThenNotFoundExceptionIsThrown() {

        var request = getTokenRequestDto("armin", "wrong");
        var user = getUser(1L, "armin", "hashed-1234");

        when(userRepository.findByUsername("armin")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong", "hashed-1234")).thenReturn(false);

        assertThrows(NotFoundException.class, () -> tokenService.createToken(request));
    }

    @Test
    void givenValidClientCredentialsWhenCreateClientCredentialsTokenThenTokenHasOpsReadScope() {

        var request = getClientCredentialsTokenRequestDto(OPS_CLIENT_ID, OPS_CLIENT_SECRET);

        TokenResponseDto response = tokenService.createClientCredentialsToken(request);

        var claims = Jwts.parser()
            .verifyWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)))
            .build()
            .parseSignedClaims(response.getAccessToken())
            .getPayload();

        assertThat(response.getTokenType()).isEqualTo("Bearer");
        assertThat(response.getExpiresIn()).isEqualTo(OPS_EXPIRATION);
        assertThat(claims.getSubject()).isEqualTo(OPS_CLIENT_ID);
        assertThat(claims.get("scope")).isEqualTo(OPS_SCOPE);
        assertThat(claims.getExpiration()).isAfter(claims.getIssuedAt());
    }

    @Test
    void givenInvalidClientIdWhenCreateClientCredentialsTokenThenInvalidClientExceptionIsThrown() {

        var request = getClientCredentialsTokenRequestDto("unknown-client", OPS_CLIENT_SECRET);

        assertThrows(InvalidClientException.class, () -> tokenService.createClientCredentialsToken(request));
    }

    @Test
    void givenInvalidClientSecretWhenCreateClientCredentialsTokenThenInvalidClientExceptionIsThrown() {

        var request = getClientCredentialsTokenRequestDto(OPS_CLIENT_ID, "wrong-secret");

        assertThrows(InvalidClientException.class, () -> tokenService.createClientCredentialsToken(request));
    }
}
