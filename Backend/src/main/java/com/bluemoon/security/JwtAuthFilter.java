package com.bluemoon.security;

import com.bluemoon.exception.GlobalExceptionHandler;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Đọc header "Authorization: Bearer ..." và đặt SecurityContext / Bearer-token filter.
 */
@Component
public class JwtAuthFilter extends OncePerRequestFilter {
    private static final String PENDING_ATTR = JwtAuthFilter.class.getName() + ".PASSWORD_CHANGE_PENDING";

    private final JwtService jwtService;
    private final AppUserDetailsService userDetailsService;
    private final ObjectMapper objectMapper;

    public JwtAuthFilter(JwtService jwtService, AppUserDetailsService userDetailsService, ObjectMapper objectMapper) {
        this.jwtService = jwtService;
        this.userDetailsService = userDetailsService;
        this.objectMapper = objectMapper;
    }

    /** Khi đang bị bắt đổi mật khẩu chỉ cho gọi các API này / the only APIs usable while a password change is pending. */
    private static boolean allowedWhilePasswordChangePending(String path) {
        return path.equals("/api/auth/me") || path.equals("/api/auth/change-password") || !path.startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")
                && SecurityContextHolder.getContext().getAuthentication() == null) {
            jwtService.validateAndGetUsername(header.substring(7).trim()).ifPresent(username -> {
                try {
                    UserDetails user = userDetailsService.loadUserByUsername(username);
                    if (user.isEnabled()) {
                        var auth = new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities());
                        auth.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                        SecurityContextHolder.getContext().setAuthentication(auth);
                        if (user instanceof AppUser au && au.mustChangePassword()) {
                            request.setAttribute(PENDING_ATTR, Boolean.TRUE);
                        }
                    }
                } catch (UsernameNotFoundException ignored) {
                    // Tài khoản đã bị xóa -> coi như chưa đăng nhập / deleted account -> anonymous
                }
            });
        }
        if (request.getAttribute(PENDING_ATTR) != null && !allowedWhilePasswordChangePending(request.getRequestURI())) {
            SecurityContextHolder.clearContext();
            response.setStatus(HttpStatus.FORBIDDEN.value());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setCharacterEncoding("UTF-8");
            objectMapper.writeValue(response.getOutputStream(), GlobalExceptionHandler.body(HttpStatus.FORBIDDEN,
                    "Bạn cần đổi mật khẩu lần đầu trước khi sử dụng hệ thống (PASSWORD_CHANGE_REQUIRED)", request.getRequestURI()));
            return;
        }
        chain.doFilter(request, response);
    }
}
