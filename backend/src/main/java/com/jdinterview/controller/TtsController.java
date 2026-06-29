package com.jdinterview.controller;

import com.jdinterview.dto.Dtos.TtsRequest;
import com.jdinterview.service.tts.TtsService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/tts")
public class TtsController {

    private final TtsService tts;

    public TtsController(TtsService tts) {
        this.tts = tts;
    }

    /**
     * Trả audio mp3. Nếu provider không cấu hình / lỗi -> 204 No Content,
     * frontend sẽ tự fallback sang browser SpeechSynthesis.
     */
    @PostMapping(produces = "audio/mpeg")
    public ResponseEntity<byte[]> synthesize(@Valid @RequestBody TtsRequest req) {
        byte[] audio = tts.synthesize(req.text(), req.voiceId());
        if (audio == null || audio.length == 0) {
            return ResponseEntity.noContent().build();
        }
        return ResponseEntity.status(HttpStatus.OK)
                .contentType(MediaType.parseMediaType("audio/mpeg"))
                .body(audio);
    }

    @GetMapping("/provider")
    public String provider() {
        return tts.provider();
    }
}
