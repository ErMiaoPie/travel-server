package ermiao.travelserver.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.time.Instant;
import java.util.Date;

/**
 * JWT 签发与解析，使用 HS256。
 */
@Service
public class JwtService {

    private static final int MIN_KEY_BYTES = 32;

    private final JwtProperties properties;
    private final SecretKey key;

    public JwtService(JwtProperties properties) {
        this.properties = properties;
        byte[] keyBytes;
        try {
            keyBytes = Decoders.BASE64.decode(properties.getSecret());
        } catch (RuntimeException e) {
            throw new IllegalStateException(
                    "jwt.secret 必须是 Base64 编码的字符串，可用 `openssl rand -base64 48` 生成", e);
        }
        if (keyBytes.length < MIN_KEY_BYTES) {
            throw new IllegalStateException("jwt.secret 解码后至少需要 32 字节（256 位）");
        }
        this.key = Keys.hmacShaKeyFor(keyBytes);
    }

    public String generateToken(LoginUser user) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(String.valueOf(user.id()))
                .issuer(properties.getIssuer())
                .claim("username", user.username())
                .claim("role", user.role())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(properties.getExpiration())))
                .signWith(key, Jwts.SIG.HS256)
                .compact();
    }

    /**
     * @throws JwtException 签名无效、过期、issuer 不匹配等
     */
    public LoginUser parseToken(String token) {
        Claims claims = Jwts.parser()
                .verifyWith(key)
                .requireIssuer(properties.getIssuer())
                .build()
                .parseSignedClaims(token)
                .getPayload();
        Long userId = Long.valueOf(claims.getSubject());
        return new LoginUser(
                userId,
                claims.get("username", String.class),
                claims.get("role", String.class));
    }

    public long getExpirationSeconds() {
        return properties.getExpiration().toSeconds();
    }
}
