package ermiao.travelserver.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import ermiao.travelserver.common.ErrorCode;
import ermiao.travelserver.common.UserStatus;
import ermiao.travelserver.entity.SysUser;
import ermiao.travelserver.entity.TravelPlan;
import ermiao.travelserver.entity.UserFootprint;
import ermiao.travelserver.exception.BusinessException;
import ermiao.travelserver.mapper.SysUserMapper;
import ermiao.travelserver.mapper.TravelPlanMapper;
import ermiao.travelserver.mapper.UserFootprintMapper;
import ermiao.travelserver.request.UpdateProfileRequest;
import ermiao.travelserver.response.UserInfoResponse;
import ermiao.travelserver.response.UserStatsResponse;
import ermiao.travelserver.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final SysUserMapper userMapper;
    private final TravelPlanMapper planMapper;
    private final UserFootprintMapper footprintMapper;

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

    @Override
    public UserStatsResponse getStats(Long userId) {
        requireActiveUser(userId);

        // TravelPlan 带 @TableLogic，统计时自动排除已逻辑删除的行程
        long planCount = planMapper.selectCount(Wrappers.<TravelPlan>lambdaQuery()
                .eq(TravelPlan::getUserId, userId));
        long footprintCount = footprintMapper.selectCount(Wrappers.<UserFootprint>lambdaQuery()
                .eq(UserFootprint::getUserId, userId));

        int level = calculateLevel(footprintCount, planCount);
        UserStatsResponse stats = new UserStatsResponse();
        stats.setFootprintCount(footprintCount);
        stats.setPlanCount(planCount);
        stats.setLevel(level);
        stats.setLevelTitle(levelTitle(level));
        return stats;
    }

    /**
     * 等级规则：足迹每个城市计 2 点经历，每份行程计 1 点，每 3 点升一级，封顶 10 级。
     */
    private int calculateLevel(long footprintCount, long planCount) {
        long experience = footprintCount * 2 + planCount;
        return (int) Math.min(10, 1 + experience / 3);
    }

    private String levelTitle(int level) {
        if (level <= 2) {
            return "旅行新星";
        }
        if (level <= 4) {
            return "城市漫游者";
        }
        if (level <= 6) {
            return "环游探索者";
        }
        if (level <= 8) {
            return "资深旅行家";
        }
        return "环球达人";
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
