package ermiao.travelserver.service.impl;

import ermiao.travelserver.common.ErrorCode;
import ermiao.travelserver.common.UserRole;
import ermiao.travelserver.common.UserStatus;
import ermiao.travelserver.entity.SysUser;
import ermiao.travelserver.exception.BusinessException;
import ermiao.travelserver.mapper.SysUserMapper;
import ermiao.travelserver.request.LoginRequest;
import ermiao.travelserver.request.RegisterRequest;
import ermiao.travelserver.response.LoginResponse;
import ermiao.travelserver.security.JwtService;
import ermiao.travelserver.security.LoginUser;
import ermiao.travelserver.support.MybatisPlusTestSupport;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    @Mock
    private SysUserMapper userMapper;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private JwtService jwtService;

    private AuthServiceImpl authService;

    @BeforeAll
    static void initTableInfo() {
        MybatisPlusTestSupport.initTableInfo(SysUser.class);
    }

    @BeforeEach
    void setUp() {
        authService = new AuthServiceImpl(userMapper, passwordEncoder, jwtService);
    }

    @Test
    void register_shouldCreateUserWithDefaultsAndReturnToken() {
        RegisterRequest request = new RegisterRequest();
        request.setUsername("  alice  ");
        request.setPassword("secret1");
        when(userMapper.selectCount(any())).thenReturn(0L);
        when(passwordEncoder.encode("secret1")).thenReturn("encoded");
        when(userMapper.insert(any(SysUser.class))).thenAnswer(invocation -> {
            SysUser user = invocation.getArgument(0);
            user.setId(10L);
            return 1;
        });
        when(jwtService.generateToken(any(LoginUser.class))).thenReturn("jwt-token");
        when(jwtService.getExpirationSeconds()).thenReturn(86400L);

        LoginResponse response = authService.register(request);

        assertThat(response.getAccessToken()).isEqualTo("jwt-token");
        assertThat(response.getTokenType()).isEqualTo("Bearer");
        assertThat(response.getExpiresIn()).isEqualTo(86400L);
        assertThat(response.getUser().getId()).isEqualTo(10L);
        assertThat(response.getUser().getUsername()).isEqualTo("alice");
        assertThat(response.getUser().getNickname()).isEqualTo("alice");

        ArgumentCaptor<SysUser> captor = ArgumentCaptor.forClass(SysUser.class);
        verify(userMapper).insert(captor.capture());
        SysUser saved = captor.getValue();
        assertThat(saved.getUsername()).isEqualTo("alice");
        assertThat(saved.getPassword()).isEqualTo("encoded");
        assertThat(saved.getRole()).isEqualTo(UserRole.USER.name());
        assertThat(saved.getStatus()).isEqualTo(UserStatus.ACTIVE.name());
        assertThat(saved.getDeleted()).isZero();
    }

    @Test
    void register_shouldKeepTrimmedNickname() {
        RegisterRequest request = new RegisterRequest();
        request.setUsername("alice");
        request.setPassword("secret1");
        request.setNickname("  小爱  ");
        when(userMapper.selectCount(any())).thenReturn(0L);
        when(passwordEncoder.encode(any())).thenReturn("encoded");
        when(jwtService.generateToken(any())).thenReturn("token");
        when(jwtService.getExpirationSeconds()).thenReturn(1L);

        authService.register(request);

        ArgumentCaptor<SysUser> captor = ArgumentCaptor.forClass(SysUser.class);
        verify(userMapper).insert(captor.capture());
        assertThat(captor.getValue().getNickname()).isEqualTo("小爱");
    }

    @Test
    void register_duplicateUsername_shouldThrowUsernameExists() {
        RegisterRequest request = new RegisterRequest();
        request.setUsername("alice");
        request.setPassword("secret1");
        when(userMapper.selectCount(any())).thenReturn(1L);

        assertThatThrownBy(() -> authService.register(request))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.USERNAME_EXISTS);
        verify(userMapper, never()).insert(any(SysUser.class));
        verify(passwordEncoder, never()).encode(any());
    }

    @Test
    void register_concurrentDuplicate_shouldMapDuplicateKeyToUsernameExists() {
        RegisterRequest request = new RegisterRequest();
        request.setUsername("alice");
        request.setPassword("secret1");
        when(userMapper.selectCount(any())).thenReturn(0L);
        when(passwordEncoder.encode(any())).thenReturn("encoded");
        when(userMapper.insert(any(SysUser.class))).thenThrow(new DuplicateKeyException("dup"));

        assertThatThrownBy(() -> authService.register(request))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.USERNAME_EXISTS);
    }

    @Test
    void register_passwordExceeding72Bytes_shouldThrowParamError() {
        RegisterRequest request = new RegisterRequest();
        request.setUsername("alice");
        request.setPassword("a".repeat(73));
        when(userMapper.selectCount(any())).thenReturn(0L);

        assertThatThrownBy(() -> authService.register(request))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.PARAM_ERROR);
        verify(passwordEncoder, never()).encode(any());
    }

    @Test
    void login_success_shouldReturnTokenAndUser() {
        LoginRequest request = new LoginRequest();
        request.setUsername(" alice ");
        request.setPassword("secret1");
        SysUser user = activeUser("alice");
        when(userMapper.selectOne(any())).thenReturn(user);
        when(passwordEncoder.matches("secret1", user.getPassword())).thenReturn(true);
        when(jwtService.generateToken(any(LoginUser.class))).thenReturn("jwt-token");
        when(jwtService.getExpirationSeconds()).thenReturn(3600L);

        LoginResponse response = authService.login(request);

        assertThat(response.getAccessToken()).isEqualTo("jwt-token");
        assertThat(response.getUser().getUsername()).isEqualTo("alice");
        ArgumentCaptor<LoginUser> captor = ArgumentCaptor.forClass(LoginUser.class);
        verify(jwtService).generateToken(captor.capture());
        assertThat(captor.getValue().id()).isEqualTo(1L);
        assertThat(captor.getValue().role()).isEqualTo(UserRole.USER.name());
    }

    @Test
    void login_userNotFound_shouldReturnLoginFailed() {
        LoginRequest request = new LoginRequest();
        request.setUsername("nobody");
        request.setPassword("secret1");
        when(userMapper.selectOne(any())).thenReturn(null);

        assertThatThrownBy(() -> authService.login(request))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.LOGIN_FAILED);
    }

    @Test
    void login_wrongPassword_shouldReturnLoginFailed() {
        LoginRequest request = new LoginRequest();
        request.setUsername("alice");
        request.setPassword("wrong");
        SysUser user = activeUser("alice");
        when(userMapper.selectOne(any())).thenReturn(user);
        when(passwordEncoder.matches("wrong", user.getPassword())).thenReturn(false);

        assertThatThrownBy(() -> authService.login(request))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.LOGIN_FAILED);
    }

    @Test
    void login_disabledAccount_shouldReturnAccountDisabled() {
        LoginRequest request = new LoginRequest();
        request.setUsername("alice");
        request.setPassword("secret1");
        SysUser user = activeUser("alice");
        user.setStatus(UserStatus.DISABLED.name());
        when(userMapper.selectOne(any())).thenReturn(user);
        when(passwordEncoder.matches("secret1", user.getPassword())).thenReturn(true);

        assertThatThrownBy(() -> authService.login(request))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.ACCOUNT_DISABLED);
    }

    @Test
    void login_passwordExceeding72Bytes_shouldThrowParamErrorBeforeQuery() {
        LoginRequest request = new LoginRequest();
        request.setUsername("alice");
        request.setPassword("中".repeat(25));

        assertThatThrownBy(() -> authService.login(request))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.PARAM_ERROR);
        verify(userMapper, never()).selectOne(any());
    }

    private static SysUser activeUser(String username) {
        SysUser user = new SysUser();
        user.setId(1L);
        user.setUsername(username);
        user.setNickname("小爱");
        user.setPassword("encoded");
        user.setRole(UserRole.USER.name());
        user.setStatus(UserStatus.ACTIVE.name());
        return user;
    }
}
