package ermiao.travelserver.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import ermiao.travelserver.common.ErrorCode;
import ermiao.travelserver.common.UserRole;
import ermiao.travelserver.common.UserStatus;
import ermiao.travelserver.entity.SysUser;
import ermiao.travelserver.exception.BusinessException;
import ermiao.travelserver.mapper.SysUserMapper;
import ermiao.travelserver.response.PageResponse;
import ermiao.travelserver.response.UserInfoResponse;
import ermiao.travelserver.security.AdminGuard;
import ermiao.travelserver.service.AdminUserService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class AdminUserServiceImpl implements AdminUserService {

    private static final Logger log = LoggerFactory.getLogger(AdminUserServiceImpl.class);
    private static final long MAX_PAGE_SIZE = 50;

    private final AdminGuard adminGuard;
    private final SysUserMapper userMapper;

    @Override
    public PageResponse<UserInfoResponse> pageUsers(Long operatorId, long page, long size,
                                                    String keyword, String role, String status) {
        adminGuard.requireAdmin(operatorId);
        if (page < 1 || size < 1 || size > MAX_PAGE_SIZE) {
            throw new BusinessException(ErrorCode.PARAM_ERROR);
        }
        String roleFilter = parseRoleIfPresent(role);
        String statusFilter = parseStatusIfPresent(status);
        String keywordFilter = StringUtils.hasText(keyword) ? keyword.trim() : null;

        Page<SysUser> result = userMapper.selectPage(
                Page.of(page, size),
                Wrappers.<SysUser>lambdaQuery()
                        .eq(roleFilter != null, SysUser::getRole, roleFilter)
                        .eq(statusFilter != null, SysUser::getStatus, statusFilter)
                        .and(keywordFilter != null, wrapper -> wrapper
                                .like(SysUser::getUsername, keywordFilter)
                                .or()
                                .like(SysUser::getNickname, keywordFilter))
                        .orderByDesc(SysUser::getId));

        List<UserInfoResponse> records = result.getRecords().stream()
                .map(UserInfoResponse::from)
                .toList();
        return PageResponse.of(result.getCurrent(), result.getSize(), result.getTotal(), records);
    }

    @Override
    public UserInfoResponse updateUserStatus(Long operatorId, Long userId, String status) {
        adminGuard.requireAdmin(operatorId);
        String targetStatus = parseStatus(status);
        SysUser target = requireUser(userId);
        if (targetStatus.equals(target.getStatus())) {
            return UserInfoResponse.from(target);
        }
        if (UserStatus.DISABLED.name().equals(targetStatus)) {
            if (Objects.equals(operatorId, userId)) {
                throw new BusinessException(ErrorCode.ADMIN_SELF_OPERATION);
            }
            if (UserRole.ADMIN.name().equals(target.getRole()) && countActiveAdmins() <= 1) {
                throw new BusinessException(ErrorCode.LAST_ADMIN_PROTECTED);
            }
        }

        SysUser patch = new SysUser();
        patch.setId(userId);
        patch.setStatus(targetStatus);
        userMapper.updateById(patch);
        log.info("管理端修改用户状态: operatorId={}, userId={}, status={}", operatorId, userId, targetStatus);
        return UserInfoResponse.from(userMapper.selectById(userId));
    }

    @Override
    public UserInfoResponse updateUserRole(Long operatorId, Long userId, String role) {
        adminGuard.requireAdmin(operatorId);
        String targetRole = parseRole(role);
        SysUser target = requireUser(userId);
        if (targetRole.equals(target.getRole())) {
            return UserInfoResponse.from(target);
        }
        if (UserRole.USER.name().equals(targetRole)) {
            if (Objects.equals(operatorId, userId)) {
                throw new BusinessException(ErrorCode.ADMIN_SELF_OPERATION);
            }
            if (UserRole.ADMIN.name().equals(target.getRole())
                    && UserStatus.ACTIVE.name().equals(target.getStatus())
                    && countActiveAdmins() <= 1) {
                throw new BusinessException(ErrorCode.LAST_ADMIN_PROTECTED);
            }
        }

        SysUser patch = new SysUser();
        patch.setId(userId);
        patch.setRole(targetRole);
        userMapper.updateById(patch);
        log.info("管理端修改用户角色: operatorId={}, userId={}, role={}", operatorId, userId, targetRole);
        return UserInfoResponse.from(userMapper.selectById(userId));
    }

    private SysUser requireUser(Long userId) {
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }
        return user;
    }

    private long countActiveAdmins() {
        return userMapper.selectCount(Wrappers.<SysUser>lambdaQuery()
                .eq(SysUser::getRole, UserRole.ADMIN.name())
                .eq(SysUser::getStatus, UserStatus.ACTIVE.name()));
    }

    private String parseRoleIfPresent(String role) {
        return StringUtils.hasText(role) ? parseRole(role) : null;
    }

    private String parseStatusIfPresent(String status) {
        return StringUtils.hasText(status) ? parseStatus(status) : null;
    }

    private String parseRole(String role) {
        try {
            return UserRole.valueOf(role.trim().toUpperCase(Locale.ROOT)).name();
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new BusinessException(ErrorCode.PARAM_ERROR);
        }
    }

    private String parseStatus(String status) {
        try {
            return UserStatus.valueOf(status.trim().toUpperCase(Locale.ROOT)).name();
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new BusinessException(ErrorCode.PARAM_ERROR);
        }
    }
}
