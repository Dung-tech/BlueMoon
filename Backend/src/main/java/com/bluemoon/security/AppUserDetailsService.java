package com.bluemoon.security;

import com.bluemoon.repository.TaiKhoanRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Nạp tài khoản từ bảng tai_khoan / Loads accounts from tai_khoan. */
@Service
public class AppUserDetailsService implements UserDetailsService {
    private final TaiKhoanRepository repo;

    public AppUserDetailsService(TaiKhoanRepository repo) {
        this.repo = repo;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String username) {
        return repo.findByTenDangNhap(username).map(AppUser::from)
                .orElseThrow(() -> new UsernameNotFoundException("Không tìm thấy tài khoản"));
    }
}
