package ermiao.travelserver.service;

import ermiao.travelserver.request.UpdateProfileRequest;
import ermiao.travelserver.response.UserInfoResponse;
import ermiao.travelserver.response.UserStatsResponse;

public interface UserService {

    UserInfoResponse getCurrentUser(Long userId);

    UserInfoResponse updateProfile(Long userId, UpdateProfileRequest request);

    /**
     * 个人中心统计：足迹城市数、生成行程数与等级。
     */
    UserStatsResponse getStats(Long userId);
}
