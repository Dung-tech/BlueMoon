package com.bluemoon.security;

import com.bluemoon.domain.TaiKhoan;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

/**
 * Người dùng đã xác thực (principal) / Authenticated principal.
 */
public record AppUser(Long id, String username, String passwordHash, String role, Long cuDanId, boolean enabled)
        implements UserDetails {

    public static AppUser from(TaiKhoan tk) {
        return new AppUser(tk.getId(), tk.getTenDangNhap(), tk.getMatKhauHash(), tk.getVaiTro().name(),
                tk.getCuDan() == null ? null : tk.getCuDan().getId(), tk.isKichHoat());
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role));
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public String getUsername() {
        return username;
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }
}
