package ermiao.travelserver.security;

import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private static JwtProperties props(String secret, String issuer, Duration expiration) {
        JwtProperties properties = new JwtProperties();
        properties.setSecret(secret);
        properties.setIssuer(issuer);
        properties.setExpiration(expiration);
        return properties;
    }

    private static String validSecret() {
        return Base64.getEncoder().encodeToString("0123456789012345678901234567890123456789".getBytes());
    }

    @Test
    void generateAndParseToken_shouldRoundTripClaims() {
        JwtService jwtService = new JwtService(props(validSecret(), "travel-server", Duration.ofHours(1)));
        LoginUser user = new LoginUser(42L, "alice", "ADMIN");

        String token = jwtService.generateToken(user);
        LoginUser parsed = jwtService.parseToken(token);

        assertThat(parsed.id()).isEqualTo(42L);
        assertThat(parsed.username()).isEqualTo("alice");
        assertThat(parsed.role()).isEqualTo("ADMIN");
        assertThat(jwtService.getExpirationSeconds()).isEqualTo(3600L);
    }

    @Test
    void constructor_invalidBase64Secret_shouldThrow() {
        assertThatThrownBy(() -> new JwtService(props("not-base64!!", "issuer", Duration.ofHours(1))))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Base64");
    }

    @Test
    void constructor_tooShortSecret_shouldThrow() {
        String shortSecret = Base64.getEncoder().encodeToString("short".getBytes());
        assertThatThrownBy(() -> new JwtService(props(shortSecret, "issuer", Duration.ofHours(1))))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("32");
    }

    @Test
    void parseToken_tamperedToken_shouldThrowJwtException() {
        JwtService jwtService = new JwtService(props(validSecret(), "travel-server", Duration.ofHours(1)));
        String token = jwtService.generateToken(new LoginUser(1L, "alice", "USER"));

        assertThatThrownBy(() -> jwtService.parseToken(token + "tampered"))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void parseToken_wrongIssuer_shouldThrowJwtException() {
        String secret = validSecret();
        JwtService issuerA = new JwtService(props(secret, "issuer-a", Duration.ofHours(1)));
        JwtService issuerB = new JwtService(props(secret, "issuer-b", Duration.ofHours(1)));
        String token = issuerA.generateToken(new LoginUser(1L, "alice", "USER"));

        assertThatThrownBy(() -> issuerB.parseToken(token))
                .isInstanceOf(JwtException.class);
    }
}
