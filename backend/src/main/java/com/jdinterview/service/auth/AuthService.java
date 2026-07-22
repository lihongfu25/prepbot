package com.jdinterview.service.auth;

import com.jdinterview.dto.Dtos.*;
import com.jdinterview.model.RefreshToken;
import com.jdinterview.model.User;
import com.jdinterview.repository.RefreshTokenRepository;
import com.jdinterview.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;

@Service
public class AuthService {

    private final UserRepository users;
    private final RefreshTokenRepository refreshTokens;
    private final PasswordHasher hasher;
    private final TokenService tokens;
    private final SecureRandom rnd = new SecureRandom();

    @Value("${app.auth.refresh-ttl-seconds:1209600}")
    private long refreshTtlSeconds;

    public AuthService(UserRepository users, RefreshTokenRepository refreshTokens,
                       PasswordHasher hasher, TokenService tokens) {
        this.users = users;
        this.refreshTokens = refreshTokens;
        this.hasher = hasher;
        this.tokens = tokens;
    }

    @Transactional
    public AuthResponse register(AuthRequest req) {
        String email = norm(req.email());
        if (email.isBlank() || req.password() == null || req.password().length() < 8)
            throw new IllegalArgumentException("Email/mật khẩu không hợp lệ (mật khẩu tối thiểu 8 ký tự).");
        if (users.existsByEmailIgnoreCase(email))
            throw new IllegalArgumentException("Email đã được đăng ký.");

        User u = new User();
        u.setEmail(email);
        u.setName(req.name() == null || req.name().isBlank() ? email.split("@")[0] : req.name().trim());
        u.setPasswordHash(hasher.hash(req.password()));
        users.save(u);
        return issueTokens(u);
    }

    @Transactional
    public AuthResponse login(AuthRequest req) {
        String email = norm(req.email());
        User u = users.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new IllegalArgumentException("Email hoặc mật khẩu không đúng."));
        if (!hasher.matches(req.password(), u.getPasswordHash()))
            throw new IllegalArgumentException("Email hoặc mật khẩu không đúng.");
        return issueTokens(u);
    }

    /**
     * Đổi refresh token lấy access token mới + refresh token mới (ROTATION).
     * - Token không tồn tại / hết hạn -> lỗi.
     * - Token đã bị thu hồi mà vẫn bị dùng -> nghi ngờ bị đánh cắp (REUSE) -> thu hồi toàn bộ session của user.
     */
    @Transactional
    public AuthResponse refresh(RefreshRequest req) {
        String hash = sha256(req.refreshToken());
        RefreshToken rt = refreshTokens.findByTokenHash(hash)
                .orElseThrow(() -> new IllegalArgumentException("Refresh token không hợp lệ."));

        if (rt.isRevoked()) {
            // Phát hiện tái sử dụng token đã thu hồi -> khoá tất cả phiên của user này.
            refreshTokens.revokeAllForUserId(rt.getUserId());
            throw new IllegalArgumentException("Refresh token đã bị thu hồi. Vui lòng đăng nhập lại.");
        }
        if (rt.getExpiresAt().isBefore(Instant.now()))
            throw new IllegalArgumentException("Refresh token đã hết hạn. Vui lòng đăng nhập lại.");

        // rotation: thu hồi token cũ, cấp cặp mới
        rt.setRevoked(true);
        refreshTokens.save(rt);

        User u = users.findById(rt.getUserId())
                .orElseThrow(() -> new IllegalArgumentException("Tài khoản không tồn tại."));
        return issueTokens(u);
    }

    /** Đăng xuất: thu hồi refresh token hiện tại. */
    @Transactional
    public void logout(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) return;
        refreshTokens.findByTokenHash(sha256(refreshToken)).ifPresent((rt) -> {
            rt.setRevoked(true);
            refreshTokens.save(rt);
        });
    }

    /* ===================== helpers ===================== */

    private AuthResponse issueTokens(User u) {
        String access = tokens.issue(u.getId().toString());
        String rawRefresh = randomToken();
        RefreshToken rt = new RefreshToken();
        rt.setTokenHash(sha256(rawRefresh));
        rt.setUserId(u.getId());
        rt.setExpiresAt(Instant.now().plusSeconds(refreshTtlSeconds));
        refreshTokens.save(rt);
        return new AuthResponse(access, rawRefresh, u.getEmail(), u.getName());
    }

    private String randomToken() {
        byte[] b = new byte[32];
        rnd.nextBytes(b);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(b);
    }

    private static String sha256(String s) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] d = md.digest(s.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(d.length * 2);
            for (byte x : d) sb.append(String.format("%02x", x));
            return sb.toString();
        } catch (Exception e) {
            throw new RuntimeException("Lỗi hash token: " + e.getMessage());
        }
    }

    private static String norm(String s) { return s == null ? "" : s.trim().toLowerCase(); }
}
