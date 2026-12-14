package ermiao.travelserver.service;

import ermiao.travelserver.request.UpdateProfileRequest;
import ermiao.travelserver.response.UserInfoResponse;

public interface UserService {

    UserInfoResponse getCurrentUser(Long userId);

    UserInfoResponse updateProfile(Long userId, UpdateProfileRequest request);
}
