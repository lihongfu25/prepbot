package com.jdinterview.service.tts;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import java.util.HashMap;
import java.util.Map;

/**
 * TTS qua microservice Python edge-tts (neural voices Microsoft, miễn phí, có tiếng Việt).
 * Kích hoạt khi app.tts.provider = edge (mặc định).
 */
@Service
@ConditionalOnProperty(name = "app.tts.provider", havingValue = "edge", matchIfMissing = true)
public class EdgeTtsService implements TtsService {

    private static final Logger log = LoggerFactory.getLogger(EdgeTtsService.class);

    private final WebClient http;

    @Value("${app.tts.edge.base-url:http://localhost:8001}")
    private String baseUrl;
    @Value("${app.tts.edge.voice:vi-VN-HoaiMyNeural}")
    private String defaultVoice;

    public EdgeTtsService(WebClient.Builder builder) {
        this.http = builder.build();
    }

    @Override
    public byte[] synthesize(String text, String voiceId) {
        if (text == null || text.isBlank()) return null;
        Map<String, Object> body = new HashMap<>();
        body.put("text", text);
        body.put("voice", (voiceId != null && !voiceId.isBlank()) ? voiceId : defaultVoice);
        try {
            return http.post()
                    .uri(baseUrl + "/tts")
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_OCTET_STREAM, MediaType.parseMediaType("audio/mpeg"))
                    .bodyValue(body)
                    .retrieve()
                    .bodyToMono(byte[].class)
                    .block();
        } catch (WebClientResponseException e) {
            // service trả lỗi (vd 502 khi edge-tts không ra được mạng) -> log nguyên nhân
            log.warn("edge-tts {} lỗi {}: {}", baseUrl, e.getStatusCode(), e.getResponseBodyAsString());
            return null;
        } catch (Exception e) {
            // không gọi được service (sai URL/không chạy) -> log để chẩn đoán
            log.warn("Không gọi được edge-tts tại {}/tts: {}", baseUrl, e.toString());
            return null;
        }
    }

    @Override
    public String provider() {
        return "edge";
    }
}
