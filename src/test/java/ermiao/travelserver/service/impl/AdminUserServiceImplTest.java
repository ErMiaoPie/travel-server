package ermiao.travelserver.service.impl;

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
import ermiao.travelserver.support.MybatisPlusTestSupport;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminUserServiceImplTest {

    @Mock
    private AdminGuard adminGuard;
    @Mock
    private SysUserMapper userMapper;

    private AdminUserServiceImpl adminUserService;

    @BeforeAll
    static void initTableInfo() {
        MybatisPlusTestSupport.initTableInfo(SysUser.class);
    }

    @BeforeEach
    void setUp() {
        adminUserService = new AdminUserServiceImpl(adminGuard, userMapper);
    }

    @Test
    void pageUsers_invalidParamsOrFilters_shouldThrowParamError() {
        assertThatThrownBy(() -> adminUserService.pageUsers(1L, 0, 10, null, null, null))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.PARAM_ERROR);
        assertThatThrownBy(() -> adminUserService.pageUsers(1L, 1, 51, null, null, null))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.PARAM_ERROR);
        assertThatThrownBy(() -> adminUserService.pageUsers(1L, 1, 10, null, "BOSS", null))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.PARAM_ERROR);
        assertThatThrownBy(() -> adminUserService.pageUsers(1L, 1, 10, null, null, "BANNED"))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.PARAM_ERROR);
    }

    @Test
    @SuppressWarnings("unchecked")
    void pageUsers_success_shouldMapRecords() {
        Page<SysUser> page = new Page<>(1, 10, 1);
        page.setRecords(List.of(user(2L, "bob", UserRole.USER, UserStatus.ACTIVE)));
        doReturn(page).when(userMapper).selectPage(any(), any());

        PageResponse<UserInfoResponse> response =
                adminUserService.pageUsers(1L, 1, 10, " bo ", " user ", " active ");

        assertThat(response.getTotal()).isEqualTo(1);
        assertThat(response.getRecords()).extracting(UserInfoResponse::getUsername).containsExactly("bob");
        verify(adminGuard).requireAdmin(1L);
    }

    @Test
    void updateUserStatus_invalidStatus_shouldThrowParamError() {
        assertThatThrownBy(() -> adminUserService.updateUserStatus(1L, 2L, "UNKNOWN"))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.PARAM_ERROR);
        verify(userMapper, never()).selectById(any());
    }

    @Test
    void updateUserStatus_userNotFound_shouldThrowUserNotFound() {
        when(userMapper.selectById(2L)).thenReturn(null);

        assertThatThrownBy(() -> adminUserService.updateUserStatus(1L, 2L, "DISABLED"))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.USER_NOT_FOUND);
    }

    @Test
    void updateUserStatus_sameStatus_shouldReturnTargetWithoutUpdate() {
        SysUser target = user(2L, "bob", UserRole.USER, UserStatus.ACTIVE);
        when(userMapper.selectById(2L)).thenReturn(target);

        UserInfoResponse response = adminUserService.updateUserStatus(1L, 2L, "active");

        assertThat(response.getStatus()).isEqualTo(UserStatus.ACTIVE.name());
        verify(userMapper, never()).updateById(any(SysUser.class));
    }

    @Test
    void updateUserStatus_selfDisable_shouldThrowAdminSelfOperation() {
        SysUser target = user(1L, "admin", UserRole.ADMIN, UserStatus.ACTIVE);
        when(userMapper.selectById(1L)).thenReturn(target);

        assertThatThrownBy(() -> adminUserService.updateUserStatus(1L, 1L, "DISABLED"))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.ADMIN_SELF_OPERATION);
        verify(userMapper, never()).updateById(any(SysUser.class));
    }

    @Test
    void updateUserStatus_disableLastActiveAdmin_shouldBeProtected() {
        SysUser target = user(2L, "admin2", UserRole.ADMIN, UserStatus.ACTIVE);
        when(userMapper.selectById(2L)).thenReturn(target);
        when(userMapper.selectCount(any())).thenReturn(1L);

        assertThatThrownBy(() -> adminUserService.updateUserStatus(1L, 2L, "DISABLED"))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.LAST_ADMIN_PROTECTED);
        verify(userMapper, never()).updateById(any(SysUser.class));
    }

    @Test
    void updateUserStatus_disableAdminWhenOtherAdminExists_shouldSucceed() {
        SysUser target = user(2L, "admin2", UserRole.ADMIN, UserStatus.ACTIVE);
        SysUser updated = user(2L, "admin2", UserRole.ADMIN, UserStatus.DISABLED);
        when(userMapper.selectById(2L)).thenReturn(target, updated);
        when(userMapper.selectCount(any())).thenReturn(2L);

        UserInfoResponse response = adminUserService.updateUserStatus(1L, 2L, "DISABLED");

        ArgumentCaptor<SysUser> captor = ArgumentCaptor.forClass(SysUser.class);
        verify(userMapper).updateById(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo(UserStatus.DISABLED.name());
        assertThat(response.getStatus()).isEqualTo(UserStatus.DISABLED.name());
    }

    @Test
    void updateUserStatus_disableNormalUser_shouldSucceed() {
        SysUser target = user(2L, "bob", UserRole.USER, UserStatus.ACTIVE);
        SysUser updated = user(2L, "bob", UserRole.USER, UserStatus.DISABLED);
        when(userMapper.selectById(2L)).thenReturn(target, updated);

        UserInfoResponse response = adminUserService.updateUserStatus(1L, 2L, "DISABLED");

        assertThat(response.getStatus()).isEqualTo(UserStatus.DISABLED.name());
        verify(userMapper, never()).selectCount(any());
    }

    @Test
    void updateUserRole_invalidRole_shouldThrowParamError() {
        assertThatThrownBy(() -> adminUserService.updateUserRole(1L, 2L, "ROOT"))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.PARAM_ERROR);
    }

    @Test
    void updateUserRole_sameRole_shouldReturnTargetWithoutUpdate() {
        SysUser target = user(2L, "bob", UserRole.USER, UserStatus.ACTIVE);
        when(userMapper.selectById(2L)).thenReturn(target);

        UserInfoResponse response = adminUserService.updateUserRole(1L, 2L, "user");

        assertThat(response.getRole()).isEqualTo(UserRole.USER.name());
        verify(userMapper, never()).updateById(any(SysUser.class));
    }

    @Test
    void updateUserRole_selfDemote_shouldThrowAdminSelfOperation() {
        SysUser target = user(1L, "admin", UserRole.ADMIN, UserStatus.ACTIVE);
        when(userMapper.selectById(1L)).thenReturn(target);

        assertThatThrownBy(() -> adminUserService.updateUserRole(1L, 1L, "USER"))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.ADMIN_SELF_OPERATION);
    }

    @Test
    void updateUserRole_demoteLastActiveAdmin_shouldBeProtected() {
        SysUser target = user(2L, "admin2", UserRole.ADMIN, UserStatus.ACTIVE);
        when(userMapper.selectById(2L)).thenReturn(target);
        when(userMapper.selectCount(any())).thenReturn(1L);

        assertThatThrownBy(() -> adminUserService.updateUserRole(1L, 2L, "USER"))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.LAST_ADMIN_PROTECTED);
        verify(userMapper, never()).updateById(any(SysUser.class));
    }

    @Test
    void updateUserRole_demoteDisabledAdmin_shouldSucceedWithoutCountCheck() {
        SysUser target = user(2L, "admin2", UserRole.ADMIN, UserStatus.DISABLED);
        SysUser updated = user(2L, "admin2", UserRole.USER, UserStatus.DISABLED);
        when(userMapper.selectById(2L)).thenReturn(target, updated);

        UserInfoResponse response = adminUserService.updateUserRole(1L, 2L, "USER");

        assertThat(response.getRole()).isEqualTo(UserRole.USER.name());
        verify(userMapper, never()).selectCount(any());
    }

    @Test
    void updateUserRole_promoteUser_shouldSucceed() {
        SysUser target = user(2L, "bob", UserRole.USER, UserStatus.ACTIVE);
        SysUser updated = user(2L, "bob", UserRole.ADMIN, UserStatus.ACTIVE);
        when(userMapper.selectById(2L)).thenReturn(target, updated);

        UserInfoResponse response = adminUserService.updateUserRole(1L, 2L, "ADMIN");

        assertThat(response.getRole()).isEqualTo(UserRole.ADMIN.name());
        ArgumentCaptor<SysUser> captor = ArgumentCaptor.forClass(SysUser.class);
        verify(userMapper).updateById(captor.capture());
        assertThat(captor.getValue().getRole()).isEqualTo(UserRole.ADMIN.name());
    }

    private static SysUser user(Long id, String username, UserRole role, UserStatus status) {
        SysUser user = new SysUser();
        user.setId(id);
        user.setUsername(username);
        user.setNickname(username);
        user.setRole(role.name());
        user.setStatus(status.name());
        return user;
    }
}
