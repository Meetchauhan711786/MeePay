package com.seven11.merchant.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.sql.Date;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.UUID;

@Component
public class JwtUtil
{
    @Value("${jwt.secret-key}")
    private String secretKey;

    private SecretKey getSecretKey(){
        return Keys.hmacShaKeyFor(secretKey.getBytes(StandardCharsets.UTF_8));
    }

    public String generateAccessToken(String email, UUID merchantId,String role){
        Instant now=Instant.now();
        return Jwts.builder()
                .subject(email)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(60*100)))
                .claim("merchantId",merchantId)
                .claim("role",role)
                .signWith(getSecretKey())
                .compact();
    }

    public Claims verifyAccessToken(String accesstoken){
        return  Jwts.parser()
                .verifyWith(getSecretKey())
                .build()
                .parseSignedClaims(accesstoken)
                .getPayload();
    }

    public String extractRoles(Claims claims){
        return claims.get("role",String.class);
    }

    public String  extractMerchantId(Claims claims){
        return claims.get("merchantId",String.class);
    }
}
