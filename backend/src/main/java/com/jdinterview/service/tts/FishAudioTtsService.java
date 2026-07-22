package com.jdinterview.service.tts;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import java.util.HashMap;
import java.util.Map;

/**
 * Fish Audio S2.1 (TTS). Chỉ kích hoạt khi app.tts.provider = fishaudio.
 * Docs: https://docs.fish.audio  (endpoint POST /v1/tts trả audio bytes).
 */
@Service
@ConditionalOnProperty(name = "app.tts.provider", havingValue = "fishaudio")
public class FishAudioTtsService implements TtsService {

    private final WebClient http;

    @Value("${app.tts.fishaudio.api-key:}")
    private String apiKey;
    @Value("${app.tts.fishaudio.base-url:https://api.fish.audio}")
    private String baseUrl;
    @Value("${app.tts.fishaudio.model-id:}")
    private String defaultModelId;
    @Value("${app.tts.fishaudio.format:mp3}")
    private String format;

    public FishAudioTtsService(WebClient.Builder builder) {
        this.http = builder.build();
    }

    @Override
    public byte[] synthesize(String text, String voiceId) {
        if (apiKey == null || apiKey.isBlank()) {
            // không cấu hình -> trả null để frontend dùng browser SpeechSynthesis
            return null;
        }
        Map<String, Object> body = new HashMap<>();
        body.put("text", text);
        body.put("format", format);
        String ref = (voiceId != null && !voiceId.isBlank()) ? voiceId : defaultModelId;
        if (ref != null && !ref.isBlank()) body.put("reference_id", ref);

        try {
            return http.post()
                    .uri(baseUrl + "/v1/tts")
                    .header("Authorization", "Bearer " + apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_OCTET_STREAM)
                    .bodyValue(body)
                    .retrieve()
                    .bodyToMono(byte[].class)
                    .block();
        } catch (Exception e) {
            // lỗi gọi Fish Audio -> null để frontend fallback, không làm hỏng cuộc phỏng vấn
            return null;
        }
    }

    @Override
    public String provider() {
        return "fishaudio";
    }
}
