package org.example.backend.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.util.Date;

@Service
public class JwtService {

    // Move your shared secret key here
    private final SecretKey jwtSecretKey = Keys.hmacShaKeyFor("my-super-secret-key-that-is-at-least-32-chars-long!".getBytes());

    public String generateToken(String email, String name) {
        return Jwts.builder()
                .subject(email)
                .claim("name", name)
                .issuedAt(new java.util.Date())
                .expiration(new java.util.Date(System.currentTimeMillis() + 86400000))
                .signWith(jwtSecretKey) // Using the shared key1
                .compact();
    }
    public String extractEmail(String token) {
        return Jwts.parser()
                .verifyWith(jwtSecretKey) // Replaces setSigningKey
                .build()
                .parseSignedClaims(token) // Replaces parseClaimsJws
                .getPayload()             // Replaces getBody
                .getSubject();
    }

    public boolean isTokenValid(String token) {
        try {
            Jwts.parser()
                    .verifyWith(jwtSecretKey)
                    .build()
                    .parseSignedClaims(token);
            return true;
        } catch (Exception e) {
            // Print the WHOLE error. This will tell you if it's expired or tampered with.
            e.printStackTrace();
            return false;
        }
    }
}