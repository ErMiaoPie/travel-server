package ermiao.travelserver.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI travelServerOpenApi(@Value("${info.app.version:0.0.1-SNAPSHOT}") String version) {
        return new OpenAPI().info(new Info()
                .title("travel-server API")
                .description("AI 旅行规划服务接口文档，包含行程生成与 SSE 流式对话接口。")
                .version(version));
    }
}
