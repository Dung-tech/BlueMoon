package com.bluemoon;

import com.bluemoon.security.AppUser;
import com.bluemoon.security.JwtService;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Kiểm thử JWT / JWT unit tests. */
class JwtServiceTest {
    private final JwtService jwt = new JwtService("unit-test-secret-key-that-is-long-enough-123", 60_000);
    private final AppUser user = new AppUser(1L, "admin", "x", "ADMIN", null, null, true, false);

    @Test
    void generateAndValidate() {
        String token = jwt.generate(user);
        assertThat(jwt.validateAndGetUsername(token)).contains("admin");
    }

    @Test
    void tamperedTokenIsRejected() {
        String token = jwt.generate(user);
        String tampered = token.substring(0, token.length() - 2) + (token.endsWith("A") ? "BB" : "AA");
        assertThat(jwt.validateAndGetUsername(tampered)).isEmpty();
        assertThat(jwt.validateAndGetUsername("not-a-jwt")).isEmpty();
    }

    @Test
    void tokenFromOtherSecretIsRejected() {
        JwtService other = new JwtService("another-secret-key-which-is-also-long-enough-456", 60_000);
        assertThat(jwt.validateAndGetUsername(other.generate(user))).isEmpty();
    }

    @Test
    void shortSecretFailsFast() {
        assertThatThrownBy(() -> new JwtService("short", 1000)).isInstanceOf(IllegalStateException.class);
    }
}
