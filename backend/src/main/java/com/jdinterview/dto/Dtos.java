package com.jdinterview.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.List;
import java.util.UUID;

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
            String lang,
            boolean first,
            List<Turn> history
    ) {}

    public record NextQuestionResponse(String question) {}

    /** Một lượt phỏng vấn gộp: FE gửi audio, BE STT + sinh câu hỏi mới trong 1 call. */
    public record TurnPayload(
            String jd,
            String role,
            String level,
            String interviewType,
            String lang,
            List<Turn> history,
            boolean expectQuestion   // false = câu trả lời cuối, chỉ cần transcribe
    ) {}

    public record TurnResponse(String answer, String question) {}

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
            UUID jdId,
            String title,
            String company,
            String role,
            String level,
            String interviewType,
            Integer durationMin,
            List<QaPair> qa,
            ScoreResponse score
    ) {}

    /* ===================== Auth ===================== */
    public record AuthRequest(@NotBlank String email, @NotBlank String password, String name) {}
    public record AuthResponse(String token, String refreshToken, String email, String name) {}
    public record RefreshRequest(@NotBlank String refreshToken) {}

    /* ===================== Job Descriptions ===================== */
    public record JdCreateRequest(
            @NotBlank String body,
            String title,
            String company,
            String level
    ) {}

    /** Kết quả AI đọc file JD & tự map các trường (để prefill form). */
    public record JdExtract(String role, String level, String company, String body) {}

    public record JdView(
            UUID id,
            String title,
            String company,
            String level,
            List<String> skills,
            String date,        // dd/MM/yyyy
            String status       // ready | interviewed | new
    ) {}

    /** Chi tiết 1 JD (kèm body + kết quả match nếu đã kiểm tra). */
    public record JdDetail(
            UUID id,
            String title,
            String company,
            String role,
            String level,
            String body,
            Integer matchFitScore,          // null = chưa kiểm tra độ phù hợp
            List<String> matchMatched,
            List<String> matchMissing,
            String matchSuggestion,
            String matchedAt                // dd/MM/yyyy
    ) {}

    /* ===================== CV & Match ===================== */
    public record CvView(UUID id, String fileName, String summary, List<String> skills, String createdAt) {}
    public record MatchResult(int fitScore, List<String> matched, List<String> missing, String suggestion) {}

    /* ===================== Knowledge ===================== */
    public record ConceptView(UUID id, String title, String why, String core, boolean done) {}
    public record TopicView(UUID id, String name, String priority, List<ConceptView> items) {}

    /* ===================== Interview list ===================== */
    public record InterviewListItem(
            UUID id,
            UUID jdId,          // JD gốc để "vào phòng" lại
            String title,
            String company,
            String date,        // dd/MM/yyyy
            String duration,    // "32 phút" | "—"
            String questions,   // "8 câu"
            Double score,       // thang /10, null nếu chưa chấm
            String status       // done | pending
    ) {}

    /** Chi tiết 1 buổi phỏng vấn đã lưu để xem lại kết quả. */
    public record SessionReport(
            UUID id,
            UUID jdId,
            String title,
            String company,
            String role,
            String level,
            String interviewType,
            Integer durationMin,
            String date,
            ScoreResponse score,
            List<QaPair> qa
    ) {}

    /* ===================== Dashboard ===================== */
    public record DashboardResponse(
            int jdCount,
            int interviewCount,
            String avgScore,    // thang /10, 1 chữ số thập phân
            int topicsToReview,
            List<JdView> recentJds,
            List<InterviewListItem> recentInterviews
    ) {}
}
