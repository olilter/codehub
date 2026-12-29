package com.codehub.security;

import com.codehub.config.CodeHubProperties;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class JwtUtilTest {

    private static CodeHubProperties propsWith(String secret, int hours) {
        CodeHubProperties props = new CodeHubProperties();
        CodeHubProperties.Jwt jwt = new CodeHubProperties.Jwt();
        jwt.setSecret(secret);
        jwt.setExpireHours(hours);
        props.setJwt(jwt);
        return props;
    }

    @Test
    void generateAndParseRoundTrip() {
        JwtUtil util = new JwtUtil(propsWith("a".repeat(64), 24));
        String token = util.generate(42L, "alice");
        Claims claims = util.parse(token);
        assertEquals("42", claims.getSubject());
        assertEquals("alice", claims.get("username", String.class));
    }

    @Test
    void blankOrPlaceholderSecretRejected() {
        assertThrows(IllegalStateException.class, () -> new JwtUtil(propsWith("", 24)));
        assertThrows(IllegalStateException.class, () -> new JwtUtil(propsWith(null, 24)));
        assertThrows(IllegalStateException.class, () -> new JwtUtil(propsWith("change-me-to-a-long-random-secret", 24)));
    }

    @Test
    void tokenFromAnotherKeyRejected() {
        JwtUtil issuer = new JwtUtil(propsWith("a".repeat(64), 24));
        JwtUtil other = new JwtUtil(propsWith("b".repeat(64), 24));
        String token = issuer.generate(1L, "x");
        assertThrows(Exception.class, () -> other.parse(token));
    }

    @Test
    void expiredTokenRejected() {
        JwtUtil util = new JwtUtil(propsWith("a".repeat(64), -1));
        String token = util.generate(1L, "x");
        assertThrows(Exception.class, () -> util.parse(token));
    }
}
