package com.sergiplca.api_gateway.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sergiplca.api_gateway.model.dto.token.ClientCredentialsTokenRequestDto;
import com.sergiplca.api_gateway.model.dto.token.TokenRequestDto;
import com.sergiplca.api_gateway.service.TokenService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.stream.Stream;

import static com.sergiplca.api_gateway.fixtures.TokenFixtures.getClientCredentialsTokenRequestDto;
import static com.sergiplca.api_gateway.fixtures.TokenFixtures.getTokenRequestDto;
import static com.sergiplca.api_gateway.fixtures.TokenFixtures.getTokenResponseDto;
import static org.hamcrest.CoreMatchers.equalTo;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(TokenController.class)
class TokenControllerTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TokenService tokenService;

    @Test
    void givenTokenRequestDtoWhenCreateTokenThenItIsCreated() throws Exception {

        var tokenRequestDto = getTokenRequestDto();

        when(tokenService.createToken(tokenRequestDto)).thenReturn(getTokenResponseDto());

        mockMvc
            .perform(post("/auth/token")
                .contentType("application/json")
                .content(objectMapper.writeValueAsString(tokenRequestDto)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.accessToken", equalTo("ey1234")))
            .andExpect(jsonPath("$.tokenType", equalTo("Bearer")))
            .andExpect(jsonPath("$.expiresIn", equalTo(1)));
    }

    @ParameterizedTest
    @MethodSource("tokenRequestDtoProvider")
    void givenInvalidTokenRequestDtoWhenCreateTokenThenFailsWithValidationError(
        TokenRequestDto dto, String errorPath, List<String> errorMessages) throws Exception {

        mockMvc
            .perform(post("/auth/token")
                .contentType("application/json")
                .content(objectMapper.writeValueAsString(dto)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.detail", equalTo("One or more fields are invalid")))
            .andExpect(jsonPath("$.status", equalTo(400)))
            .andExpect(jsonPath("$.title", equalTo("Validation failed")))
            .andExpect(jsonPath(errorPath, containsInAnyOrder(errorMessages.toArray())));
    }

    @Test
    void givenClientCredentialsTokenRequestDtoWhenCreateClientCredentialsTokenThenItIsCreated() throws Exception {

        var clientCredentialsTokenRequestDto = getClientCredentialsTokenRequestDto();

        when(tokenService.createClientCredentialsToken(clientCredentialsTokenRequestDto)).thenReturn(getTokenResponseDto());

        mockMvc
            .perform(post("/auth/token/client")
                .contentType("application/json")
                .content(objectMapper.writeValueAsString(clientCredentialsTokenRequestDto)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.accessToken", equalTo("ey1234")))
            .andExpect(jsonPath("$.tokenType", equalTo("Bearer")))
            .andExpect(jsonPath("$.expiresIn", equalTo(1)));
    }

    @ParameterizedTest
    @MethodSource("clientCredentialsTokenRequestDtoProvider")
    void givenInvalidClientCredentialsTokenRequestDtoWhenCreateClientCredentialsTokenThenFailsWithValidationError(
        ClientCredentialsTokenRequestDto dto, String errorPath, List<String> errorMessages) throws Exception {

        mockMvc
            .perform(post("/auth/token/client")
                .contentType("application/json")
                .content(objectMapper.writeValueAsString(dto)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.detail", equalTo("One or more fields are invalid")))
            .andExpect(jsonPath("$.status", equalTo(400)))
            .andExpect(jsonPath("$.title", equalTo("Validation failed")))
            .andExpect(jsonPath(errorPath, containsInAnyOrder(errorMessages.toArray())));
    }

    private static Stream<Arguments> tokenRequestDtoProvider() {

        return Stream.of(
            Arguments.of(getTokenRequestDto(null, "1234"), "$.errors.username",
                List.of("username must be present")),
            Arguments.of(getTokenRequestDto("armin", null), "$.errors.password",
                List.of("password must be present"))
        );
    }

    private static Stream<Arguments> clientCredentialsTokenRequestDtoProvider() {

        return Stream.of(
            Arguments.of(getClientCredentialsTokenRequestDto(null, "secret"), "$.errors.clientId",
                List.of("clientId must be present and not be blank")),
            Arguments.of(getClientCredentialsTokenRequestDto("payment-ops-mcp-server", null), "$.errors.clientSecret",
                List.of("clientSecret must be present and not be blank"))
        );
    }
}
