package com.jdinterview.controller;

import com.jdinterview.dto.Dtos.*;
import com.jdinterview.model.InterviewSession;
import com.jdinterview.service.GeminiService;
import com.jdinterview.service.ScoringService;
import com.jdinterview.service.SessionService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class InterviewController {

    private final GeminiService gemini;
    private final ScoringService scoring;
    private final SessionService sessions;

    public InterviewController(GeminiService gemini, ScoringService scoring, SessionService sessions) {
        this.gemini = gemini;
        this.scoring = scoring;
        this.sessions = sessions;
    }

    /** Phân tích JD -> study plan. */
    @PostMapping("/analyze")
    public StudyPlan analyze(@Valid @RequestBody AnalyzeRequest req) {
        return gemini.analyzeJd(req);
    }

    /** Lấy câu hỏi tiếp theo / follow-up dựa trên lịch sử. */
    @PostMapping("/next-question")
    public NextQuestionResponse nextQuestion(@Valid @RequestBody NextQuestionRequest req) {
        return new NextQuestionResponse(gemini.nextQuestion(req));
    }

    /** Chấm điểm toàn bộ buổi phỏng vấn (có trọng số). */
    @PostMapping("/score")
    public ScoreResponse score(@Valid @RequestBody ScoreRequest req) {
        return scoring.score(req);
    }

    /** Lưu kết quả buổi phỏng vấn vào Supabase. */
    @PostMapping("/sessions")
    public InterviewSession save(@RequestBody SaveSessionRequest req) {
        return sessions.save(req);
    }

    /** Lịch sử các buổi phỏng vấn gần đây. */
    @GetMapping("/sessions")
    public List<InterviewSession> recent() {
        return sessions.recent();
    }

    @GetMapping("/sessions/{id}")
    public InterviewSession get(@PathVariable Long id) {
        return sessions.get(id);
    }
}
