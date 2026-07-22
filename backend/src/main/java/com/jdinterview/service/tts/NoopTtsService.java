package com.jdinterview.service.tts;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

/** Tắt TTS server-side (app.tts.provider=none) -> frontend tự dùng giọng trình duyệt. */
@Service
@ConditionalOnProperty(name = "app.tts.provider", havingValue = "none")
public class NoopTtsService implements TtsService {

    @Override
    public byte[] synthesize(String text, String voiceId) {
        return null;
    }

    @Override
    public String provider() {
        return "none";
    }
}
