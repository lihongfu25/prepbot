package com.jdinterview.service.auth;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;

/**
 * Token JWT-lite ký bằng HMAC-SHA256 (không cần thư viện JWT ngoài).
 * Cấu trúc: base64url(header).base64url(payload).base64url(signature)
 */
@Service
public class TokenService {

    private final ObjectMapper mapper = new ObjectMapper();
    private final byte[] secret;
    private final long ttlSeconds;

    private static final Logger log = LoggerFactory.getLogger(TokenService.class);
    private static final String DEV_SECRET = "dev-secret-change-me";

    public TokenService(@Value("${app.auth.secret:" + DEV_SECRET + "}") String secret,
                        @Value("${app.auth.access-ttl-seconds:900}") long ttlSeconds) {
        if (DEV_SECRET.equals(secret) || secret.length() < 32) {
            // Secret mặc định/quá ngắn -> token có thể bị giả mạo. Chỉ chấp nhận khi dev local.
            log.warn("=== AUTH_SECRET đang dùng giá trị dev mặc định hoặc quá ngắn (<32 ký tự). "
                    + "TUYỆT ĐỐI không chạy production như vậy — set AUTH_SECRET đủ mạnh! ===");
        }
        this.secret = secret.getBytes(StandardCharsets.UTF_8);
        this.ttlSeconds = ttlSeconds; // access token ngắn hạn, mặc định 15 phút
    }

    /** @param subject id user (UUID dạng chuỗi) làm subject của token. */
    public String issue(String subject) {
        try {
            long now = System.currentTimeMillis() / 1000;
            String header = b64(mapper.writeValueAsBytes(Map.of("alg", "HS256", "typ", "JWT")));
            String payload = b64(mapper.writeValueAsBytes(Map.of("sub", subject, "iat", now, "exp", now + ttlSeconds)));
            String signingInput = header + "." + payload;
            String sig = b64(hmac(signingInput.getBytes(StandardCharsets.UTF_8)));
            return signingInput + "." + sig;
        } catch (Exception e) {
            throw new RuntimeException("Không tạo được token: " + e.getMessage());
        }
    }

    /** @return subject (id user) nếu token hợp lệ & chưa hết hạn; null nếu không hợp lệ. */
    public String verify(String token) {
        try {
            if (token == null) return null;
            String[] parts = token.split("\\.");
            if (parts.length != 3) return null;
            String signingInput = parts[0] + "." + parts[1];
            String expected = b64(hmac(signingInput.getBytes(StandardCharsets.UTF_8)));
            if (!constantTimeEquals(expected, parts[2])) return null;
            JsonNode payload = mapper.readTree(unb64(parts[1]));
            long exp = payload.path("exp").asLong(0);
            if (exp < System.currentTimeMillis() / 1000) return null;
            return payload.path("sub").asText(null);
        } catch (Exception e) {
            return null;
        }
    }

    private byte[] hmac(byte[] data) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret, "HmacSHA256"));
        return mac.doFinal(data);
    }

    private static boolean constantTimeEquals(String a, String b) {
        if (a.length() != b.length()) return false;
        int r = 0;
        for (int i = 0; i < a.length(); i++) r |= a.charAt(i) ^ b.charAt(i);
        return r == 0;
    }

    private static String b64(byte[] b) { return Base64.getUrlEncoder().withoutPadding().encodeToString(b); }
    private static byte[] unb64(String s) { return Base64.getUrlDecoder().decode(s); }
}
