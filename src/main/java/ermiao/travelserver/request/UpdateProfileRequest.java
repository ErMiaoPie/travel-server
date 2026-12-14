package ermiao.travelserver.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 修改个人资料：字段为 null 表示不修改。
 */
@Schema(description = "修改个人资料请求")
@Data
public class UpdateProfileRequest {

    @Schema(description = "昵称", example = "环游小野")
    @Size(max = 50, message = "昵称长度不能超过 50 个字符")
    private String nickname;

    @Schema(description = "头像 URL", example = "https://example.com/avatar.png")
    @Size(max = 500, message = "头像 URL 不能超过 500 个字符")
    private String avatarUrl;
}
