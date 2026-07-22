package com.jdinterview.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.jdinterview.dto.Dtos.*;
import com.jdinterview.model.Cv;
import com.jdinterview.repository.CvRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class CvService {

    static final DateTimeFormatter DATE_FMT =
            DateTimeFormatter.ofPattern("dd/MM/yyyy").withZone(ZoneId.systemDefault());

    private final CvRepository repo;
    private final GeminiService gemini;

    public CvService(CvRepository repo, GeminiService gemini) {
        this.repo = repo;
        this.gemini = gemini;
    }

    /** Upload CV: AI đọc file -> lưu summary/skills/rawText theo user. */
    @Transactional
    public CvView upload(UUID userId, byte[] file, String mime, String fileName) {
        JsonNode j = gemini.extractCvRaw(file, mime);
        Cv cv = new Cv();
        cv.setUserId(userId);
        cv.setFileName(fileName);
        cv.setSummary(j.path("summary").asText(""));
        cv.setRawText(j.path("text").asText(""));
        List<String> skills = new ArrayList<>();
        j.path("skills").forEach(s -> skills.add(s.asText("")));
        cv.setSkills(skills);
        return toView(repo.save(cv));
    }

    @Transactional(readOnly = true)
    public CvView current(UUID userId) {
        return repo.findFirstByUserIdOrderByCreatedAtDesc(userId).map(CvService::toView).orElse(null);
    }

    @Transactional(readOnly = true)
    public Cv currentEntity(UUID userId) {
        return repo.findFirstByUserIdOrderByCreatedAtDesc(userId).orElse(null);
    }

    static CvView toView(Cv cv) {
        return new CvView(cv.getId(), cv.getFileName(), cv.getSummary(), cv.getSkills(),
                DATE_FMT.format(cv.getCreatedAt()));
    }
}
