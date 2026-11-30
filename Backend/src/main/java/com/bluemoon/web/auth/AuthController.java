package com.bluemoon.web.auth;

import com.bluemoon.dto.Requests.ChangePasswordRequest;
import com.bluemoon.dto.Requests.LoginRequest;
import com.bluemoon.dto.Responses.LoginResponse;
import com.bluemoon.dto.Responses.UserInfo;
import com.bluemoon.security.CurrentUser;
import com.bluemoon.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** Xác thực / Authentication endpoints. */
@Tag(name = "Auth")
@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @Operation(summary = "Đăng nhập, nhận JWT / Login and receive a JWT")
    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest req) {
        return authService.login(req);
    }

    @Operation(summary = "Thông tin tài khoản hiện tại / Current account")
    @GetMapping("/me")
    public UserInfo me() {
        return authService.me(CurrentUser.get().id());
    }

    @Operation(summary = "Đổi mật khẩu / Change password")
    @PostMapping("/change-password")
    public Map<String, String> changePassword(@Valid @RequestBody ChangePasswordRequest req) {
        authService.changePassword(CurrentUser.get().id(), req);
        return Map.of("message", "Đổi mật khẩu thành công");
    }
}
