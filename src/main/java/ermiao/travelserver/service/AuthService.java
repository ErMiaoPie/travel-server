package ermiao.travelserver.service;

import ermiao.travelserver.request.LoginRequest;
import ermiao.travelserver.request.RegisterRequest;
import ermiao.travelserver.response.LoginResponse;

public interface AuthService {

    /**
     * 注册成功后直接签发 JWT，前端无需再次登录。
     */
    LoginResponse register(RegisterRequest request);

    LoginResponse login(LoginRequest request);
}
