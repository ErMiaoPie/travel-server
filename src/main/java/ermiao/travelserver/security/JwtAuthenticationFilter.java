package ermiao.travelserver.security;

import ermiao.travelserver.common.UserStatus;
import ermiao.travelserver.entity.SysUser;
import ermiao.travelserver.mapper.SysUserMapper;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * 解析 Authorization: Bearer &lt;token&gt;，成功则写入 SecurityContext。
 * <p>
 * token 缺失或非法时不直接返回 401，而是交给 SecurityConfig 的 EntryPoint 按接口是否需要登录统一处理：
 * 公开接口（登录/注册）即使携带过期 token 也能正常访问。
 * <p>
 * 解析出 userId 后会再查一次数据库，确认用户仍存在且处于启用状态，并以数据库中的角色为准：
 * 管理员禁用/降级用户后，旧 token 立即失效或失去管理端权限。
 */
@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(JwtAuthenticationFilter.class);
    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtService jwtService;
    private final SysUserMapper userMapper;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String token = resolveToken(request);
        if (StringUtils.hasText(token)) {
            try {
                LoginUser tokenUser = jwtService.parseToken(token);
                SysUser user = userMapper.selectById(tokenUser.id());
                if (user == null || !UserStatus.ACTIVE.name().equals(user.getStatus())) {
                    SecurityContextHolder.clearContext();
                } else {
                    LoginUser loginUser = new LoginUser(user.getId(), user.getUsername(), user.getRole());
                    UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                            loginUser, null,
                            List.of(new SimpleGrantedAuthority("ROLE_" + loginUser.role())));
                    authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                    SecurityContextHolder.getContext().setAuthentication(authentication);
                }
            } catch (JwtException | IllegalArgumentException e) {
                log.debug("JWT 校验失败: {}", e.getMessage());
                SecurityContextHolder.clearContext();
            }
        }
        filterChain.doFilter(request, response);
    }

    private String resolveToken(HttpServletRequest request) {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null && header.regionMatches(true, 0, BEARER_PREFIX, 0, BEARER_PREFIX.length())) {
            return header.substring(BEARER_PREFIX.length()).trim();
        }
        return null;
    }
}
