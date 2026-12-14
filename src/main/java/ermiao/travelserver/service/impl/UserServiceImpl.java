package ermiao.travelserver.service.impl;

import ermiao.travelserver.common.ErrorCode;
import ermiao.travelserver.common.UserStatus;
import ermiao.travelserver.entity.SysUser;
import ermiao.travelserver.exception.BusinessException;
import ermiao.travelserver.mapper.SysUserMapper;
import ermiao.travelserver.request.UpdateProfileRequest;
import ermiao.travelserver.response.UserInfoResponse;
import ermiao.travelserver.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final SysUserMapper userMapper;

    @Override
    public UserInfoResponse getCurrentUser(Long userId) {
        return UserInfoResponse.from(requireActiveUser(userId));
    }

    @Override
    public UserInfoResponse updateProfile(Long userId, UpdateProfileRequest request) {
        SysUser current = requireActiveUser(userId);

        SysUser patch = new SysUser();
        patch.setId(userId);
        boolean changed = false;
        if (request.getNickname() != null) {
            patch.setNickname(request.getNickname().trim());
            changed = true;
        }
        if (request.getAvatarUrl() != null) {
            patch.setAvatarUrl(request.getAvatarUrl().trim());
            changed = true;
        }
        if (!changed) {
            return UserInfoResponse.from(current);
        }

        userMapper.updateById(patch);
        return UserInfoResponse.from(userMapper.selectById(userId));
    }

    private SysUser requireActiveUser(Long userId) {
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        if (!UserStatus.ACTIVE.name().equals(user.getStatus())) {
            throw new BusinessException(ErrorCode.ACCOUNT_DISABLED);
        }
        return user;
    }
}
