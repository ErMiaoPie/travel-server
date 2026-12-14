package ermiao.travelserver.response;

import ermiao.travelserver.entity.SysUser;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 对外的用户信息，绝不包含 password。
 */
@Schema(description = "用户信息")
@Data
public class UserInfoResponse {

    @Schema(description = "用户 ID")
    private Long id;

    @Schema(description = "用户名")
    private String username;

    @Schema(description = "昵称")
    private String nickname;

    @Schema(description = "头像 URL")
    private String avatarUrl;

    @Schema(description = "角色：USER / ADMIN")
    private String role;

    @Schema(description = "状态：ACTIVE / DISABLED")
    private String status;

    @Schema(description = "注册时间")
    private LocalDateTime createdAt;

    public static UserInfoResponse from(SysUser user) {
        UserInfoResponse response = new UserInfoResponse();
        response.setId(user.getId());
        response.setUsername(user.getUsername());
        response.setNickname(user.getNickname());
        response.setAvatarUrl(user.getAvatarUrl());
        response.setRole(user.getRole());
        response.setStatus(user.getStatus());
        response.setCreatedAt(user.getCreatedAt());
        return response;
    }
}
