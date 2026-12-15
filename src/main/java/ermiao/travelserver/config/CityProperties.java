package ermiao.travelserver.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * 城市模块配置，对应 application.yaml 中的 {@code city.*}。
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "city")
public class CityProperties {

    /** 城市列表 / 热门城市在 Redis 中的缓存过期时间。 */
    private Duration cacheTtl = Duration.ofMinutes(30);
}
