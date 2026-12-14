package ermiao.travelserver.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "登录 / 注册成功响应")
@Data
public class LoginResponse {

    @Schema(description = "JWT 访问令牌")
    private String accessToken;

    @Schema(description = "令牌类型", example = "Bearer")
    private String tokenType;

    @Schema(description = "有效期（秒）", example = "86400")
    private Long expiresIn;

    @Schema(description = "当前用户信息")
    private UserInfoResponse user;
}
