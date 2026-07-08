package com.sergiplca.api_gateway.controller;

import com.sergiplca.api_gateway.model.dto.token.ClientCredentialsTokenRequestDto;
import com.sergiplca.api_gateway.model.dto.token.TokenRequestDto;
import com.sergiplca.api_gateway.model.dto.token.TokenResponseDto;
import com.sergiplca.api_gateway.service.TokenService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/auth/token")
@RequiredArgsConstructor
public class TokenController implements TokenControllerSwaggerSpec {

    private final TokenService tokenService;

    @Override
    @PostMapping
    public TokenResponseDto createToken(@Valid @RequestBody TokenRequestDto tokenRequestDto) {

        return tokenService.createToken(tokenRequestDto);
    }

    @Override
    @PostMapping("/client")
    public TokenResponseDto createClientCredentialsToken(@Valid @RequestBody ClientCredentialsTokenRequestDto clientCredentialsTokenRequestDto) {

        return tokenService.createClientCredentialsToken(clientCredentialsTokenRequestDto);
    }
}
