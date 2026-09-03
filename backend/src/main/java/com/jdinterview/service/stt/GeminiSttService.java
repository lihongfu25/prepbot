package com.jdinterview.service.stt;

import com.jdinterview.service.GeminiService;
import org.springframework.stereotype.Service;

/**
 * STT dùng Gemini (multimodal) — tái sử dụng GEMINI_API_KEY, không cần provider riêng.
 */
@Service
public class GeminiSttService implements SttService {

    private final GeminiService gemini;

    public GeminiSttService(GeminiService gemini) {
        this.gemini = gemini;
    }

    @Override
    public String transcribe(byte[] audio, String mimeType, String lang) {
        return gemini.transcribe(audio, mimeType, lang);
    }

    @Override
    public String provider() {
        return "gemini";
    }
}
