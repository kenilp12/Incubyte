package com.incubyte.ticketbooking.security;

import com.incubyte.ticketbooking.entity.Role;
import com.incubyte.ticketbooking.entity.User;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private static final String SECRET =
            "dGVzdC1qd3Qtc2VjcmV0LWtleS1mb3ItaW5jdWJ5dGUtdGlja2V0LWJvb2tpbmctMjAyNg==";

    @Test
    void generatesAndValidatesTokenForMatchingUser() {
        JwtService jwtService = new JwtService(SECRET, 3_600_000L);
        User user = new User("Alice", "alice@example.com", "hash", Role.USER);

        String token = jwtService.generateToken(user);
        UserDetails userDetails = new org.springframework.security.core.userdetails.User(
                "alice@example.com",
                "hash",
                List.of(new SimpleGrantedAuthority("ROLE_USER"))
        );

        assertThat(jwtService.extractEmail(token)).isEqualTo("alice@example.com");
        assertThat(jwtService.isTokenValid(token, userDetails)).isTrue();
    }

    @Test
    void rejectsTokenForDifferentUser() {
        JwtService jwtService = new JwtService(SECRET, 3_600_000L);
        User user = new User("Alice", "alice@example.com", "hash", Role.USER);
        String token = jwtService.generateToken(user);

        UserDetails other = new org.springframework.security.core.userdetails.User(
                "bob@example.com",
                "hash",
                List.of(new SimpleGrantedAuthority("ROLE_USER"))
        );

        assertThat(jwtService.isTokenValid(token, other)).isFalse();
    }

    @Test
    void throwsOnExpiredToken() {
        JwtService jwtService = new JwtService(SECRET, -1_000L);
        User user = new User("Alice", "alice@example.com", "hash", Role.USER);
        String expiredToken = jwtService.generateToken(user);

        assertThatThrownBy(() -> jwtService.extractEmail(expiredToken))
                .isInstanceOf(JwtException.class);
    }
}
