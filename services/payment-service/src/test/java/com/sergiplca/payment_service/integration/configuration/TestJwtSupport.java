package com.sergiplca.payment_service.integration.configuration;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

import java.nio.charset.StandardCharsets;
import java.util.Date;

public class TestJwtSupport {

    private static final String SECRET = "super-secret-which-no-one-should-ever-know";

    public static String token(Long userId) {

        return Jwts.builder()
            .subject("test-user")
            .claim("userId", userId)
            .issuedAt(new Date())
            .expiration(new Date(System.currentTimeMillis() + 3_600_000))
            .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)), Jwts.SIG.HS256)
            .compact();
    }
}
