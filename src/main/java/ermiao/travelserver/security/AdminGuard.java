package ermiao.travelserver.security;

import ermiao.travelserver.common.ErrorCode;
import ermiao.travelserver.common.UserRole;
import ermiao.travelserver.common.UserStatus;
import ermiao.travelserver.entity.SysUser;
import ermiao.travelserver.exception.BusinessException;
import ermiao.travelserver.mapper.SysUserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 管理端接口的第二道权限校验（SecurityConfig 已限制 /api/admin/** 需要 ROLE_ADMIN）。
 * <p>
 * 以数据库中的实时角色和状态为准，避免 token 中的旧角色在用户被降级/禁用后仍然生效。
 */
@Component
@RequiredArgsConstructor
public class AdminGuard {

    private final SysUserMapper userMapper;

    public SysUser requireAdmin(Long userId) {
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        if (!UserStatus.ACTIVE.name().equals(user.getStatus())) {
            throw new BusinessException(ErrorCode.ACCOUNT_DISABLED);
        }
        if (!UserRole.ADMIN.name().equals(user.getRole())) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        return user;
    }
}
