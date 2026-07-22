package com.jdinterview.controller;

import com.jdinterview.dto.Dtos.*;
import com.jdinterview.service.auth.AuthService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Refresh token đi qua httpOnly cookie (JS không đọc được -> XSS không đánh cắp được phiên dài hạn).
 * Body response KHÔNG chứa refresh token; access token ngắn hạn vẫn trả về body.
 * Vẫn chấp nhận refresh token trong body để tương thích client cũ.
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private static final String REFRESH_COOKIE = "refresh_token";

    private final AuthService auth;

    @Value("${app.auth.refresh-ttl-seconds:1800}")
    private long refreshTtlSeconds;

    /** Bật khi deploy sau HTTPS (cookie chỉ gửi qua kênh mã hoá). */
    @Value("${app.auth.cookie-secure:false}")
    private boolean cookieSecure;

    public AuthController(AuthService auth) {
        this.auth = auth;
    }

    @PostMapping("/register")
    public AuthResponse register(@Valid @RequestBody AuthRequest req, HttpServletResponse res) {
        return withRefreshCookie(auth.register(req), res);
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody AuthRequest req, HttpServletResponse res) {
        return withRefreshCookie(auth.login(req), res);
    }

    /** Đổi refresh token (từ cookie, fallback body) lấy cặp token mới (rotation). */
    @PostMapping("/refresh")
    public AuthResponse refresh(@RequestBody(required = false) RefreshRequest req,
                                @CookieValue(name = REFRESH_COOKIE, required = false) String cookieToken,
                                HttpServletResponse res) {
        String token = pick(cookieToken, req);
        if (token == null)
            throw new IllegalArgumentException("Thiếu refresh token. Vui lòng đăng nhập lại.");
        return withRefreshCookie(auth.refresh(new RefreshRequest(token)), res);
    }

    /** Đăng xuất: thu hồi refresh token + xoá cookie. */
    @PostMapping("/logout")
    public Map<String, Boolean> logout(@RequestBody(required = false) RefreshRequest req,
                                       @CookieValue(name = REFRESH_COOKIE, required = false) String cookieToken,
                                       HttpServletResponse res) {
        auth.logout(pick(cookieToken, req));
        res.addHeader(HttpHeaders.SET_COOKIE, refreshCookie("", 0).toString());
        return Map.of("ok", true);
    }

    /* ===================== helpers ===================== */

    private static String pick(String cookieToken, RefreshRequest req) {
        if (cookieToken != null && !cookieToken.isBlank()) return cookieToken;
        return (req == null || req.refreshToken() == null || req.refreshToken().isBlank()) ? null : req.refreshToken();
    }

    private AuthResponse withRefreshCookie(AuthResponse full, HttpServletResponse res) {
        res.addHeader(HttpHeaders.SET_COOKIE, refreshCookie(full.refreshToken(), refreshTtlSeconds).toString());
        // Không expose refresh token trong body (chỉ nằm trong httpOnly cookie).
        return new AuthResponse(full.token(), null, full.email(), full.name());
    }

    private ResponseCookie refreshCookie(String value, long maxAgeSeconds) {
        return ResponseCookie.from(REFRESH_COOKIE, value)
                .httpOnly(true)
                .secure(cookieSecure)
                .sameSite("Lax")
                .path("/api/auth")      // chỉ gửi kèm các request /api/auth/**
                .maxAge(maxAgeSeconds)
                .build();
    }
}
