package ermiao.travelserver.service.impl;

import ermiao.travelserver.common.ErrorCode;
import ermiao.travelserver.common.UserRole;
import ermiao.travelserver.common.UserStatus;
import ermiao.travelserver.entity.SysUser;
import ermiao.travelserver.exception.BusinessException;
import ermiao.travelserver.mapper.SysUserMapper;
import ermiao.travelserver.mapper.TravelPlanMapper;
import ermiao.travelserver.mapper.UserFootprintMapper;
import ermiao.travelserver.request.UpdateProfileRequest;
import ermiao.travelserver.response.UserInfoResponse;
import ermiao.travelserver.response.UserStatsResponse;
import ermiao.travelserver.support.MybatisPlusTestSupport;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceImplTest {

    @Mock
    private SysUserMapper userMapper;
    @Mock
    private TravelPlanMapper planMapper;
    @Mock
    private UserFootprintMapper footprintMapper;

    private UserServiceImpl userService;

    @BeforeAll
    static void initTableInfo() {
        MybatisPlusTestSupport.initTableInfo(SysUser.class);
    }

    @BeforeEach
    void setUp() {
        userService = new UserServiceImpl(userMapper, planMapper, footprintMapper);
    }

    @Test
    void getCurrentUser_missingUser_shouldThrowUnauthorized() {
        when(userMapper.selectById(1L)).thenReturn(null);

        assertThatThrownBy(() -> userService.getCurrentUser(1L))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.UNAUTHORIZED);
    }

    @Test
    void getCurrentUser_disabledUser_shouldThrowAccountDisabled() {
        SysUser user = activeUser(1L, "alice");
        user.setStatus(UserStatus.DISABLED.name());
        when(userMapper.selectById(1L)).thenReturn(user);

        assertThatThrownBy(() -> userService.getCurrentUser(1L))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.ACCOUNT_DISABLED);
    }

    @Test
    void getCurrentUser_success_shouldMapFields() {
        when(userMapper.selectById(1L)).thenReturn(activeUser(1L, "alice"));

        UserInfoResponse response = userService.getCurrentUser(1L);

        assertThat(response.getId()).isEqualTo(1L);
        assertThat(response.getUsername()).isEqualTo("alice");
        assertThat(response.getNickname()).isEqualTo("昵称alice");
        assertThat(response.getRole()).isEqualTo(UserRole.USER.name());
        assertThat(response.getStatus()).isEqualTo(UserStatus.ACTIVE.name());
    }

    @Test
    void updateProfile_noFields_shouldReturnCurrentUserWithoutUpdate() {
        when(userMapper.selectById(1L)).thenReturn(activeUser(1L, "alice"));

        UserInfoResponse response = userService.updateProfile(1L, new UpdateProfileRequest());

        assertThat(response.getNickname()).isEqualTo("昵称alice");
        verify(userMapper, never()).updateById(any(SysUser.class));
    }

    @Test
    void updateProfile_withFields_shouldTrimAndUpdate() {
        SysUser current = activeUser(1L, "alice");
        SysUser updated = activeUser(1L, "alice");
        updated.setNickname("新昵称");
        updated.setAvatarUrl("https://example.com/a.png");
        when(userMapper.selectById(1L)).thenReturn(current, updated);

        UpdateProfileRequest request = new UpdateProfileRequest();
        request.setNickname("  新昵称 ");
        request.setAvatarUrl(" https://example.com/a.png ");
        UserInfoResponse response = userService.updateProfile(1L, request);

        ArgumentCaptor<SysUser> captor = ArgumentCaptor.forClass(SysUser.class);
        verify(userMapper).updateById(captor.capture());
        assertThat(captor.getValue().getId()).isEqualTo(1L);
        assertThat(captor.getValue().getNickname()).isEqualTo("新昵称");
        assertThat(captor.getValue().getAvatarUrl()).isEqualTo("https://example.com/a.png");
        assertThat(response.getNickname()).isEqualTo("新昵称");
    }

    @Test
    void getStats_shouldCalculateLevelFromFootprintsAndPlans() {
        when(userMapper.selectById(1L)).thenReturn(activeUser(1L, "alice"));
        when(planMapper.selectCount(any())).thenReturn(2L);
        when(footprintMapper.selectCount(any())).thenReturn(5L);

        UserStatsResponse stats = userService.getStats(1L);

        // experience = 5 * 2 + 2 = 12 -> level = 1 + 12 / 3 = 5
        assertThat(stats.getFootprintCount()).isEqualTo(5L);
        assertThat(stats.getPlanCount()).isEqualTo(2L);
        assertThat(stats.getLevel()).isEqualTo(5);
        assertThat(stats.getLevelTitle()).isEqualTo("环游探索者");
    }

    @Test
    void getStats_levelShouldBeCappedAtTen() {
        when(userMapper.selectById(1L)).thenReturn(activeUser(1L, "alice"));
        when(planMapper.selectCount(any())).thenReturn(50L);
        when(footprintMapper.selectCount(any())).thenReturn(50L);

        UserStatsResponse stats = userService.getStats(1L);

        assertThat(stats.getLevel()).isEqualTo(10);
        assertThat(stats.getLevelTitle()).isEqualTo("环球达人");
    }

    @Test
    void getStats_newUser_shouldBeLevelOne() {
        when(userMapper.selectById(1L)).thenReturn(activeUser(1L, "alice"));
        when(planMapper.selectCount(any())).thenReturn(0L);
        when(footprintMapper.selectCount(any())).thenReturn(0L);

        UserStatsResponse stats = userService.getStats(1L);

        assertThat(stats.getLevel()).isEqualTo(1);
        assertThat(stats.getLevelTitle()).isEqualTo("旅行新星");
    }

    private static SysUser activeUser(Long id, String username) {
        SysUser user = new SysUser();
        user.setId(id);
        user.setUsername(username);
        user.setNickname("昵称" + username);
        user.setPassword("encoded");
        user.setRole(UserRole.USER.name());
        user.setStatus(UserStatus.ACTIVE.name());
        return user;
    }
}
