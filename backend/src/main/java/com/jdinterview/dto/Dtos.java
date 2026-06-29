package com.jdinterview.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * Tất cả DTO request/response gom trong một file cho gọn.
 */
public final class Dtos {
    private Dtos() {}

    /* ===================== JD analysis ===================== */
    public record AnalyzeRequest(
            @NotBlank String jd,
            String role,
            String level,
            String interviewType,   // mixed | technical | behavioral
            Integer durationMin
    ) {}

    public record Topic(String name, String why, List<String> points) {}
    public record Resource(String title, String url) {}

    public record StudyPlan(
            String summary,
            List<Topic> topics,
            List<String> commonQuestions,
            List<Resource> resources
    ) {}

    /* ===================== Interview turn ===================== */
    public record Turn(String role, String text) {}   // role: "ai" | "user"

    public record NextQuestionRequest(
            @NotBlank String jd,
            String role,
            String level,
            String interviewType,
            boolean first,
            List<Turn> history
    ) {}

    public record NextQuestionResponse(String question) {}

    /* ===================== Scoring ===================== */
    public record QaPair(String question, String answer) {}

    public record ScoreRequest(
            String role,
            String level,
            @NotNull List<QaPair> qa
    ) {}

    public record CriterionScore(String key, int score, String comment) {}
    public record PerAnswer(int index, int score, String feedback) {}

    public record ScoreResponse(
            List<CriterionScore> criteria,
            List<PerAnswer> perAnswer,
            String overallComment,
            int overall            // điểm trung bình có trọng số (server tính)
    ) {}

    /* ===================== TTS ===================== */
    public record TtsRequest(@NotBlank String text, String voiceId) {}

    /* ===================== Session persistence ===================== */
    public record SaveSessionRequest(
            String role,
            String level,
            String interviewType,
            List<QaPair> qa,
            ScoreResponse score
    ) {}
}
