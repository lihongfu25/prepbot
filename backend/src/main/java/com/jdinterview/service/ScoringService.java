package com.jdinterview.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.jdinterview.dto.Dtos.*;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Gọi Gemini chấm điểm, rồi tính ĐIỂM TRUNG BÌNH CÓ TRỌNG SỐ theo rubric đã chốt trong plan.
 */
@Service
public class ScoringService {

    /** 4 tiêu chí + trọng số (tổng = 1.0). */
    private static final Map<String, Double> WEIGHTS = new LinkedHashMap<>();
    static {
        WEIGHTS.put("technical", 0.35);
        WEIGHTS.put("problem", 0.25);
        WEIGHTS.put("communication", 0.20);
        WEIGHTS.put("experience", 0.20);
    }

    private final GeminiService gemini;

    public ScoringService(GeminiService gemini) {
        this.gemini = gemini;
    }

    public ScoreResponse score(ScoreRequest req) {
        JsonNode j = gemini.scoreRaw(req);

        // map criteria
        Map<String, CriterionScore> byKey = new LinkedHashMap<>();
        for (JsonNode c : j.path("criteria")) {
            String key = c.path("key").asText("");
            byKey.put(key, new CriterionScore(key,
                    clamp(c.path("score").asInt(0)),
                    c.path("comment").asText("")));
        }
        List<CriterionScore> criteria = new ArrayList<>();
        double weighted = 0;
        for (var e : WEIGHTS.entrySet()) {
            CriterionScore cs = byKey.getOrDefault(e.getKey(),
                    new CriterionScore(e.getKey(), 0, ""));
            criteria.add(cs);
            weighted += cs.score() * e.getValue();
        }
        int overall = (int) Math.round(weighted);

        // per-answer
        List<PerAnswer> perAnswer = new ArrayList<>();
        int idx = 1;
        for (JsonNode p : j.path("perAnswer")) {
            perAnswer.add(new PerAnswer(
                    p.path("index").asInt(idx++),
                    clamp(p.path("score").asInt(0)),
                    p.path("feedback").asText("")));
        }

        return new ScoreResponse(criteria, perAnswer,
                j.path("overallComment").asText(""), overall);
    }

    private static int clamp(int v) { return Math.max(0, Math.min(100, v)); }
}
