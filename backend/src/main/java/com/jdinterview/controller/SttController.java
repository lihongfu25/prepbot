package com.jdinterview.controller;

import com.jdinterview.service.stt.SttService;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Map;

@RestController
@RequestMapping("/api/stt")
public class SttController {

    private final SttService stt;

    public SttController(SttService stt) {
        this.stt = stt;
    }

    /**
     * Nhận file audio (multipart) từ frontend -> trả transcript.
     * form field: "audio"
     */
    @PostMapping(consumes = "multipart/form-data")
    public Map<String, String> transcribe(@RequestParam("audio") MultipartFile audio) throws IOException {
        if (audio == null || audio.isEmpty())
            return Map.of("text", "");
        UploadGuard.requireAudio(audio);
        String mime = audio.getContentType();
        String text = stt.transcribe(audio.getBytes(), mime, "vi");
        return Map.of("text", text == null ? "" : text);
    }

    @GetMapping("/provider")
    public String provider() {
        return stt.provider();
    }
}
