package com.sergiplca.api_gateway.fixtures;

import com.sergiplca.api_gateway.model.dto.token.ClientCredentialsTokenRequestDto;
import com.sergiplca.api_gateway.model.dto.token.TokenRequestDto;
import com.sergiplca.api_gateway.model.dto.token.TokenResponseDto;

public class TokenFixtures {

    public static TokenRequestDto getTokenRequestDto() {

        return getTokenRequestDto("armin", "1234");
    }

    public static TokenRequestDto getTokenRequestDto(String username, String password) {

        var dto = new TokenRequestDto();
        dto.setUsername(username);
        dto.setPassword(password);

        return dto;
    }

    public static TokenResponseDto getTokenResponseDto() {

        var dto = new TokenResponseDto();
        dto.setAccessToken("ey1234");
        dto.setTokenType("Bearer");
        dto.setExpiresIn(1L);

        return dto;
    }

    public static ClientCredentialsTokenRequestDto getClientCredentialsTokenRequestDto() {

        return getClientCredentialsTokenRequestDto("payment-ops-mcp-server", "ops-client-secret");
    }

    public static ClientCredentialsTokenRequestDto getClientCredentialsTokenRequestDto(String clientId, String clientSecret) {

        var dto = new ClientCredentialsTokenRequestDto();
        dto.setClientId(clientId);
        dto.setClientSecret(clientSecret);

        return dto;
    }
}
