package ermiao.travelserver.security;

import ermiao.travelserver.common.ErrorCode;
import ermiao.travelserver.common.UserRole;
import ermiao.travelserver.common.UserStatus;
import ermiao.travelserver.entity.SysUser;
import ermiao.travelserver.exception.BusinessException;
import ermiao.travelserver.mapper.SysUserMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminGuardTest {

    @Mock
    private SysUserMapper userMapper;

    private AdminGuard adminGuard;

    @BeforeEach
    void setUp() {
        adminGuard = new AdminGuard(userMapper);
    }

    @Test
    void requireAdmin_missingUser_shouldThrowUnauthorized() {
        when(userMapper.selectById(1L)).thenReturn(null);

        assertThatThrownBy(() -> adminGuard.requireAdmin(1L))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.UNAUTHORIZED);
    }

    @Test
    void requireAdmin_disabledAdmin_shouldThrowAccountDisabled() {
        SysUser user = user(UserRole.ADMIN, UserStatus.DISABLED);
        when(userMapper.selectById(1L)).thenReturn(user);

        assertThatThrownBy(() -> adminGuard.requireAdmin(1L))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.ACCOUNT_DISABLED);
    }

    @Test
    void requireAdmin_nonAdmin_shouldThrowForbidden() {
        SysUser user = user(UserRole.USER, UserStatus.ACTIVE);
        when(userMapper.selectById(1L)).thenReturn(user);

        assertThatThrownBy(() -> adminGuard.requireAdmin(1L))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.FORBIDDEN);
    }

    @Test
    void requireAdmin_activeAdmin_shouldReturnUser() {
        SysUser user = user(UserRole.ADMIN, UserStatus.ACTIVE);
        when(userMapper.selectById(1L)).thenReturn(user);

        assertThat(adminGuard.requireAdmin(1L)).isSameAs(user);
    }

    private static SysUser user(UserRole role, UserStatus status) {
        SysUser user = new SysUser();
        user.setId(1L);
        user.setUsername("alice");
        user.setRole(role.name());
        user.setStatus(status.name());
        return user;
    }
}
