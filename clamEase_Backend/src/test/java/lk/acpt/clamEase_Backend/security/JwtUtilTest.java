package lk.acpt.clamEase_Backend.security;

import com.jayway.jsonpath.JsonPath;
import lk.acpt.clamEase_Backend.entity.enums.Role;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtUtilTest {

    // 64+ bytes: a long secret must not silently switch the algorithm to HS512
    private static final String SECRET = "a-long-test-secret-".repeat(5);
    private static final Clock NOW = Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);

    private final JwtUtil jwtUtil = new JwtUtil(SECRET, 15, NOW);

    @Test
    void readsUserIdFromItsOwnToken() {
        assertThat(jwtUtil.parse(jwtUtil.generateAccessToken(42L, Role.OFFICER)).map(JwtUtil.AccessToken::userId)).contains(42L);
    }

    @Test
    void tokenIsHs256WithRoleAndFifteenMinuteLifetime() {
        String[] parts = jwtUtil.generateAccessToken(42L, Role.OFFICER).split("\\.");

        assertThat(parts).hasSize(3);
        assertThat(JsonPath.<String>read(decode(parts[0]), "$.alg")).isEqualTo("HS256");
        String claims = decode(parts[1]);
        assertThat(JsonPath.<String>read(claims, "$.role")).isEqualTo("OFFICER");
        int lifetime = JsonPath.<Integer>read(claims, "$.exp") - JsonPath.<Integer>read(claims, "$.iat");
        assertThat(lifetime).isEqualTo(900);
    }

    @Test
    void rejectsExpiredToken() {
        String token = jwtUtil.generateAccessToken(42L, Role.OFFICER);
        JwtUtil later = new JwtUtil(SECRET, 15, Clock.offset(NOW, Duration.ofMinutes(16)));

        assertThat(token).isNotEmpty();
        assertThat(later.parse(token)).isEmpty();
    }

    @Test
    void rejectsTokenSignedWithAnotherSecret() {
        String token = new JwtUtil("another-secret-".repeat(5), 15, NOW).generateAccessToken(42L, Role.ADMIN);

        assertThat(token).isNotEmpty();
        assertThat(jwtUtil.parse(token)).isEmpty();
    }

    @Test
    void rejectsGarbage() {
        assertThat(jwtUtil.parse("not-a-token")).isEmpty();
        assertThat(jwtUtil.parse("")).isEmpty();
    }

    @Test
    void refusesSecretShorterThan256Bits() {
        assertThatThrownBy(() -> new JwtUtil("too-short", 15, NOW))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("JWT_SECRET");
    }

    private static String decode(String part) {
        return new String(Base64.getUrlDecoder().decode(part), StandardCharsets.UTF_8);
    }
}
