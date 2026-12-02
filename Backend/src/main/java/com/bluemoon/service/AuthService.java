package com.bluemoon.service;

import com.bluemoon.domain.TaiKhoan;
import com.bluemoon.dto.Requests.ChangePasswordRequest;
import com.bluemoon.dto.Requests.LoginRequest;
import com.bluemoon.dto.Responses.LoginResponse;
import com.bluemoon.dto.Responses.UserInfo;
import com.bluemoon.exception.ApiException;
import com.bluemoon.repository.TaiKhoanRepository;
import com.bluemoon.security.AppUser;
import com.bluemoon.security.JwtService;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

/**
 * Đăng nhập, thông tin tài khoản, đổi mật khẩu / Login, profile, password change.
 */
@Service
public class AuthService {
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final TaiKhoanRepository taiKhoanRepo;
    private final PasswordEncoder passwordEncoder;

    public AuthService(AuthenticationManager authenticationManager, JwtService jwtService,
                       TaiKhoanRepository taiKhoanRepo, PasswordEncoder passwordEncoder) {
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.taiKhoanRepo = taiKhoanRepo;
        this.passwordEncoder = passwordEncoder;
    }

    /** Xác thực và cấp JWT / authenticate and issue a JWT. */
    @Transactional
    public LoginResponse login(LoginRequest req) {
        Authentication auth = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(req.username().trim(), req.password()));
        AppUser user = (AppUser) auth.getPrincipal();
        TaiKhoan tk = taiKhoanRepo.findById(user.id()).orElseThrow();
        tk.setLanDangNhapCuoi(LocalDateTime.now(ZoneOffset.UTC));
        return new LoginResponse(jwtService.generate(user), "Bearer", jwtService.getExpirationMs(), UserInfo.of(tk));
    }

    @Transactional(readOnly = true)
    public UserInfo me(Long taiKhoanId) {
        return taiKhoanRepo.findById(taiKhoanId).map(UserInfo::of)
                .orElseThrow(() -> ApiException.notFound("Không tìm thấy tài khoản"));
    }

    /** Đổi mật khẩu sau khi kiểm tra mật khẩu cũ / change password after verifying current one. */
    @Transactional
    public void changePassword(Long taiKhoanId, ChangePasswordRequest req) {
        TaiKhoan tk = taiKhoanRepo.findById(taiKhoanId)
                .orElseThrow(() -> ApiException.notFound("Không tìm thấy tài khoản"));
        if (!passwordEncoder.matches(req.currentPassword(), tk.getMatKhauHash())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Mật khẩu hiện tại không đúng");
        }
        if (req.currentPassword().equals(req.newPassword())) {
            throw ApiException.badRequest("Mật khẩu mới phải khác mật khẩu cũ");
        }
        tk.setMatKhauHash(passwordEncoder.encode(req.newPassword()));
        tk.setMustChangePassword(false);
    }
}
