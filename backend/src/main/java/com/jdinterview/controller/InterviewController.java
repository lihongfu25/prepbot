package com.jdinterview.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jdinterview.dto.Dtos.*;
import com.jdinterview.model.InterviewSession;
import com.jdinterview.service.GeminiService;
import com.jdinterview.service.ScoringService;
import com.jdinterview.service.SessionService;
import com.jdinterview.service.stt.SttService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class InterviewController {

    private final GeminiService gemini;
    private final ScoringService scoring;
    private final SessionService sessions;
    private final SttService stt;
    private final ObjectMapper mapper = new ObjectMapper();

    public InterviewController(GeminiService gemini, ScoringService scoring, SessionService sessions, SttService stt) {
        this.gemini = gemini;
        this.scoring = scoring;
        this.sessions = sessions;
        this.stt = stt;
    }

    /**
     * Một lượt phỏng vấn GỘP: FE gửi audio câu trả lời + ngữ cảnh (payload JSON).
     * BE: STT audio -> answer; nếu expectQuestion thì sinh câu hỏi tiếp theo.
     * Trả về {answer, question} để FE render thẳng vào bản ghi (1 call, tránh giật nhịp).
     */
    @PostMapping(value = "/interview/turn", consumes = "multipart/form-data")
    public TurnResponse turn(@RequestParam("audio") MultipartFile audio,
                             @RequestParam("payload") String payloadJson) throws Exception {
        TurnPayload p = mapper.readValue(payloadJson, TurnPayload.class);
        UploadGuard.requireAudio(audio);
        String answer = (audio == null || audio.isEmpty()) ? "" : stt.transcribe(audio.getBytes(), audio.getContentType(), p.lang());

        String question = "";
        if (p.expectQuestion()) {
            List<Turn> hist = new ArrayList<>(p.history() == null ? List.of() : p.history());
            hist.add(new Turn("user", answer));
            question = gemini.nextQuestion(new NextQuestionRequest(
                    p.jd(), p.role(), p.level(), p.interviewType(), p.lang(), false, hist));
        }
        return new TurnResponse(answer, question);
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

    /** Lưu kết quả buổi phỏng vấn (gắn theo user đăng nhập). */
    @PostMapping("/sessions")
    public InterviewSession save(@RequestBody SaveSessionRequest req,
                                 @RequestAttribute(name = "authUserId", required = false) String userId) {
        return sessions.save(req, JdController.requireUserId(userId));
    }

    /** Lịch sử các buổi phỏng vấn gần đây của user. */
    @GetMapping("/sessions")
    public List<InterviewSession> recent(@RequestAttribute(name = "authUserId", required = false) String userId) {
        return sessions.recent(JdController.requireUserId(userId));
    }

    /** Chi tiết 1 buổi phỏng vấn đã lưu (để xem lại kết quả). */
    @GetMapping("/sessions/{id}")
    public SessionReport get(@PathVariable UUID id,
                             @RequestAttribute(name = "authUserId", required = false) String userId) {
        return sessions.report(id, JdController.requireUserId(userId));
    }
}
