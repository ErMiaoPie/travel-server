package ermiao.travelserver.security;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/**
 * JWT 配置。
 * <p>
 * secret 为 Base64 编码、解码后至少 32 字节的随机串（HS256）。
 * 本地可放在 application-local.yaml，生产通过 JWT_SECRET 环境变量注入。
 */
@Getter
@Setter
@Validated
@ConfigurationProperties(prefix = "jwt")
public class JwtProperties {

    @NotBlank(message = "jwt.secret 未配置：请设置 JWT_SECRET 环境变量，或在 application-local.yaml 中配置 jwt.secret")
    private String secret;

    @NotBlank
    private String issuer = "travel-server";

    @NotNull
    private Duration expiration = Duration.ofHours(24);
}
