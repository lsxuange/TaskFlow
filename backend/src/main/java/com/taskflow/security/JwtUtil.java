package com.taskflow.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class JwtUtil {

    private static final String ROLE_CLAIM = "role";
    private static final int MIN_SECRET_BYTES = 32;

    private final SecretKey signingKey;
    private final long expirationMillis;

    public JwtUtil(
            @Value("${taskflow.jwt.secret}") String secret,
            @Value("${taskflow.jwt.expiration-seconds:604800}") long expirationSeconds) {
        byte[] secretBytes = secret == null ? new byte[0] : secret.getBytes(StandardCharsets.UTF_8);
        if (secretBytes.length < MIN_SECRET_BYTES) {
            throw new IllegalStateException("taskflow.jwt.secret must be at least 32 bytes");
        }
        if (expirationSeconds <= 0) {
            throw new IllegalStateException("taskflow.jwt.expiration-seconds must be positive");
        }
        this.signingKey = Keys.hmacShaKeyFor(secretBytes);
        this.expirationMillis = Math.multiplyExact(expirationSeconds, 1000L);
    }

    public String generateToken(Long userId, String role) {
        long now = System.currentTimeMillis();
        return Jwts.builder()
                .subject(String.valueOf(userId))
                .claim(ROLE_CLAIM, role)
                .issuedAt(new Date(now))
                .expiration(new Date(now + expirationMillis))
                .signWith(signingKey, Jwts.SIG.HS256)
                .compact();
    }

    public JwtPayload parseToken(String token) {
        Claims claims = Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
        String subject = claims.getSubject();
        String role = claims.get(ROLE_CLAIM, String.class);
        if (subject == null || role == null) {
            throw new JwtException("Token is missing required claims");
        }
        Long userId;
        try {
            userId = Long.valueOf(subject);
        } catch (NumberFormatException exception) {
            throw new JwtException("Token subject is invalid", exception);
        }
        return new JwtPayload(userId, role);
    }

    public record JwtPayload(Long userId, String role) {
    }
}
