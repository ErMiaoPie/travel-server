package ermiao.travelserver.service;

import ermiao.travelserver.response.PageResponse;
import ermiao.travelserver.response.UserInfoResponse;

/**
 * 管理端用户管理。
 */
public interface AdminUserService {

    PageResponse<UserInfoResponse> pageUsers(Long operatorId, long page, long size,
                                             String keyword, String role, String status);

    UserInfoResponse updateUserStatus(Long operatorId, Long userId, String status);

    UserInfoResponse updateUserRole(Long operatorId, Long userId, String role);
}
