package ermiao.travelserver.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * 接口限流配置，对应 application.yaml 中的 {@code rate-limit.*}。
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "rate-limit")
public class RateLimitProperties {

    /** 是否开启接口限流。 */
    private boolean enabled = true;

    /** 单个时间窗口内允许的最大请求数。 */
    private int limit = 60;

    /** 限流时间窗口。 */
    private Duration window = Duration.ofMinutes(1);
}
