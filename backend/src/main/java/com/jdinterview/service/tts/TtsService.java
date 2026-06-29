package com.jdinterview.service.tts;

/**
 * Interface TTS để dễ swap nhà cung cấp (plan: Fish Audio free tier hết hạn 24/07/2026).
 * Chỉ cần viết một impl mới và đổi app.tts.provider là xong.
 */
public interface TtsService {

    /** @return audio bytes (mp3), hoặc null nếu provider này không khả dụng (frontend tự fallback). */
    byte[] synthesize(String text, String voiceId);

    /** Tên provider, khớp với app.tts.provider. */
    String provider();
}
