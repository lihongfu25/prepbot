package com.jdinterview.config;

import com.jdinterview.service.auth.TokenService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;

/**
 * Thực thi access token cho mọi /api/** (trừ /api/auth/**).
 * Access token ngắn hạn -> hết hạn nhanh -> token bị đánh cắp cũng chỉ dùng được trong thời gian rất ngắn.
 * Token không hợp lệ / hết hạn -> 401 để frontend tự refresh.
 */
@Component
public class AccessTokenFilter extends OncePerRequestFilter {

    private final TokenService tokens;

    @Value("${app.auth.enforce:true}")
    private boolean enforce;

    private final String[] allowedOrigins;

    public AccessTokenFilter(TokenService tokens,
                             @Value("${app.cors.allowed-origins}") String[] allowedOrigins) {
        this.tokens = tokens;
        this.allowedOrigins = allowedOrigins;
    }

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest req, @NonNull HttpServletResponse res,
                                    @NonNull FilterChain chain) throws ServletException, IOException {
        String path = req.getRequestURI();
        boolean skip = !enforce
                || !path.startsWith("/api/")
                || path.startsWith("/api/auth/")
                || "OPTIONS".equalsIgnoreCase(req.getMethod());   // preflight CORS

        if (skip) {
            chain.doFilter(req, res);
            return;
        }

        String header = req.getHeader("Authorization");
        String token = (header != null && header.startsWith("Bearer ")) ? header.substring(7) : null;
        String userId = (token == null) ? null : tokens.verify(token);

        if (userId == null) {
            // đảm bảo trình duyệt đọc được lỗi 401 (có CORS header)
            // — chỉ phản chiếu origin nằm trong whitelist CORS_ORIGINS, không phản chiếu origin bất kỳ.
            String origin = req.getHeader("Origin");
            if (origin != null && org.springframework.util.PatternMatchUtils.simpleMatch(allowedOrigins, origin)) {
                res.setHeader("Access-Control-Allow-Origin", origin);
                res.setHeader("Access-Control-Allow-Credentials", "true");
            }
            res.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            res.setContentType("application/json;charset=UTF-8");
            res.getWriter().write("{\"error\":\"Token không hợp lệ hoặc đã hết hạn.\"}");
            return;
        }

        req.setAttribute("authUserId", userId);
        chain.doFilter(req, res);
    }
}
