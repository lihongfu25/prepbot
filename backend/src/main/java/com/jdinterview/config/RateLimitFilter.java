package com.jdinterview.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Rate limit đơn giản (fixed window, in-memory) chống brute-force /api/auth/**
 * và hạn chế lạm dụng các endpoint gọi AI (tốn quota Gemini).
 * Đủ dùng cho 1 instance; nếu scale ngang thì thay bằng Redis/bucket4j.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RateLimitFilter extends OncePerRequestFilter {

    /** Số request tối đa / IP / phút cho /api/auth/** (login, register, refresh). */
    @Value("${app.ratelimit.auth-per-minute:15}")
    private int authPerMinute;

    /** Số request tối đa / IP / phút cho các endpoint AI đắt tiền. */
    @Value("${app.ratelimit.ai-per-minute:30}")
    private int aiPerMinute;

    private static final long WINDOW_MS = 60_000;

    private record Window(long startMs, AtomicInteger count) {}

    private final Map<String, Window> counters = new ConcurrentHashMap<>();

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest req, @NonNull HttpServletResponse res,
                                    @NonNull FilterChain chain) throws ServletException, IOException {
        String path = req.getRequestURI();
        int limit = limitFor(path, req.getMethod());
        if (limit <= 0) {
            chain.doFilter(req, res);
            return;
        }

        String key = clientIp(req) + "|" + (path.startsWith("/api/auth/") ? "auth" : "ai");
        long now = System.currentTimeMillis();

        Window w = counters.compute(key, (k, old) ->
                (old == null || now - old.startMs() >= WINDOW_MS) ? new Window(now, new AtomicInteger(0)) : old);

        if (w.count().incrementAndGet() > limit) {
            res.setStatus(429);
            res.setContentType("application/json;charset=UTF-8");
            res.getWriter().write("{\"error\":\"Quá nhiều yêu cầu. Vui lòng thử lại sau ít phút.\"}");
            return;
        }

        // dọn rác thỉnh thoảng để map không phình vô hạn
        if (counters.size() > 10_000) {
            for (Iterator<Map.Entry<String, Window>> it = counters.entrySet().iterator(); it.hasNext(); ) {
                if (now - it.next().getValue().startMs() >= WINDOW_MS) it.remove();
            }
        }

        chain.doFilter(req, res);
    }

    private int limitFor(String path, String method) {
        if ("OPTIONS".equalsIgnoreCase(method)) return 0; // preflight
        if (path.startsWith("/api/auth/")) return authPerMinute;
        if (path.equals("/api/analyze") || path.equals("/api/next-question") || path.equals("/api/score")
                || path.equals("/api/interview/turn") || path.equals("/api/stt")
                || path.startsWith("/api/jds") && "POST".equalsIgnoreCase(method)
                || path.equals("/api/cv") && "POST".equalsIgnoreCase(method)
                || path.equals("/api/tts")) {
            return aiPerMinute;
        }
        return 0;
    }

    /** Lấy IP client — ưu tiên X-Forwarded-For (đứng sau nginx). */
    private static String clientIp(HttpServletRequest req) {
        String xff = req.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isBlank()) return xff.split(",")[0].trim();
        return req.getRemoteAddr();
    }
}
