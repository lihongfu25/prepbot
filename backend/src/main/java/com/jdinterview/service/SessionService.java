package com.jdinterview.service;

import com.jdinterview.dto.Dtos.*;
import com.jdinterview.model.InterviewSession;
import com.jdinterview.model.JobDescription;
import com.jdinterview.model.QaRecord;
import com.jdinterview.repository.InterviewSessionRepository;
import com.jdinterview.repository.JobDescriptionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class SessionService {

    private final InterviewSessionRepository repo;
    private final JobDescriptionRepository jdRepo;

    public SessionService(InterviewSessionRepository repo, JobDescriptionRepository jdRepo) {
        this.repo = repo;
        this.jdRepo = jdRepo;
    }

    /** Tạo sẵn "phòng" (session pending) khi thêm JD; mỗi JD chỉ 1 phòng / user. */
    @Transactional
    public InterviewSession createRoom(JobDescription jd, UUID userId) {
        if (repo.findFirstByOwnerIdAndJdIdOrderByCreatedAtDesc(userId, jd.getId()).isPresent())
            return null; // đã có phòng
        InterviewSession s = new InterviewSession();
        s.setOwnerId(userId);
        s.setJdId(jd.getId());
        s.setTitle((jd.getTitle() == null || jd.getTitle().isBlank()) ? jd.getRole() : jd.getTitle());
        s.setCompany(jd.getCompany());
        s.setRole(jd.getRole());
        s.setLevel(jd.getLevel());
        s.setInterviewType("mixed");
        s.setStatus("pending");
        s.setQuestionCount(0);
        return repo.save(s);
    }

    @Transactional
    public InterviewSession save(SaveSessionRequest req, UUID userId) {
        // Dùng lại "phòng" đã tạo sẵn cho JD này; phỏng vấn lại thì ghi đè trên cùng phòng.
        InterviewSession s = (req.jdId() == null) ? null
                : repo.findFirstByOwnerIdAndJdIdOrderByCreatedAtDesc(userId, req.jdId()).orElse(null);
        if (s == null) {
            s = new InterviewSession();
            s.setOwnerId(userId);
        } else {
            s.getAnswers().clear();   // bỏ câu trả lời cũ khi phỏng vấn lại
        }
        s.setJdId(req.jdId());
        s.setRole(req.role());
        s.setLevel(req.level());
        s.setInterviewType(req.interviewType());
        s.setJdId(req.jdId());
        s.setTitle((req.title() == null || req.title().isBlank()) ? req.role() : req.title());
        s.setCompany(req.company());
        s.setDurationMin(req.durationMin());
        s.setQuestionCount(req.qa() == null ? 0 : req.qa().size());
        s.setStatus(req.score() != null ? "done" : "pending");

        // đánh dấu JD đã phỏng vấn (chỉ khi JD thuộc về user)
        if (req.jdId() != null) {
            jdRepo.findById(req.jdId())
                    .filter(jd -> userId != null && userId.equals(jd.getOwnerId()))
                    .ifPresent(jd -> { jd.setStatus("interviewed"); jdRepo.save(jd); });
        }

        ScoreResponse sc = req.score();
        if (sc != null) {
            s.setOverall(sc.overall());
            s.setOverallComment(sc.overallComment());
            Map<String, Integer> byKey = sc.criteria().stream()
                    .collect(Collectors.toMap(CriterionScore::key, CriterionScore::score, (a, b) -> a));
            s.setScoreTechnical(byKey.getOrDefault("technical", 0));
            s.setScoreProblem(byKey.getOrDefault("problem", 0));
            s.setScoreCommunication(byKey.getOrDefault("communication", 0));
            s.setScoreExperience(byKey.getOrDefault("experience", 0));
        }

        List<QaPair> qa = req.qa();
        if (qa != null) {
            for (int i = 0; i < qa.size(); i++) {
                QaRecord r = new QaRecord();
                r.setIdx(i + 1);
                r.setQuestion(qa.get(i).question());
                r.setAnswer(qa.get(i).answer());
                if (sc != null && sc.perAnswer() != null) {
                    final int idx = i + 1;
                    sc.perAnswer().stream().filter(p -> p.index() == idx).findFirst().ifPresent(p -> {
                        r.setScore(p.score());
                        r.setFeedback(p.feedback());
                    });
                }
                r.setSession(s);
                s.getAnswers().add(r);
            }
        }
        return repo.save(s);
    }

    @Transactional(readOnly = true)
    public List<InterviewSession> recent(UUID userId) {
        return repo.findTop20ByOwnerIdOrderByCreatedAtDesc(userId);
    }

    /** Lấy session của đúng user (tránh xem session người khác). */
    @Transactional(readOnly = true)
    public InterviewSession get(UUID id, UUID userId) {
        InterviewSession s = repo.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy buổi phỏng vấn."));
        if (userId == null || !userId.equals(s.getOwnerId()))
            throw new IllegalArgumentException("Không tìm thấy buổi phỏng vấn.");
        return s;
    }

    /** Danh sách buổi phỏng vấn của user cho màn hình Interviews / Dashboard. */
    @Transactional(readOnly = true)
    public List<InterviewListItem> list(UUID userId) {
        List<InterviewListItem> out = new ArrayList<>();
        for (InterviewSession s : repo.findTop20ByOwnerIdOrderByCreatedAtDesc(userId)) out.add(toItem(s));
        return out;
    }

    static InterviewListItem toItem(InterviewSession s) {
        boolean done = "done".equalsIgnoreCase(s.getStatus());
        Double score = done ? Math.round(s.getOverall() / 10.0 * 10.0) / 10.0 : null;
        String duration = (s.getDurationMin() != null && s.getDurationMin() > 0) ? s.getDurationMin() + " phút" : "—";
        String questions = (s.getQuestionCount() == null ? 0 : s.getQuestionCount()) + " câu";
        String title = (s.getTitle() == null || s.getTitle().isBlank()) ? s.getRole() : s.getTitle();
        return new InterviewListItem(s.getId(), s.getJdId(), title, s.getCompany(),
                JdService.DATE_FMT.format(s.getCreatedAt()), duration, questions, score, s.getStatus());
    }

    /** Chi tiết 1 buổi phỏng vấn để xem lại kết quả (dựng lại ScoreResponse + Q&A). */
    @Transactional(readOnly = true)
    public SessionReport report(UUID id, UUID userId) {
        InterviewSession s = get(id, userId);

        List<CriterionScore> criteria = List.of(
                new CriterionScore("technical", s.getScoreTechnical(), ""),
                new CriterionScore("problem", s.getScoreProblem(), ""),
                new CriterionScore("communication", s.getScoreCommunication(), ""),
                new CriterionScore("experience", s.getScoreExperience(), ""));

        List<QaRecord> answers = new ArrayList<>(s.getAnswers());
        answers.sort(java.util.Comparator.comparingInt(QaRecord::getIdx));

        List<PerAnswer> perAnswer = new ArrayList<>();
        List<QaPair> qa = new ArrayList<>();
        for (QaRecord r : answers) {
            perAnswer.add(new PerAnswer(r.getIdx(), r.getScore(), r.getFeedback()));
            qa.add(new QaPair(r.getQuestion(), r.getAnswer()));
        }

        ScoreResponse score = new ScoreResponse(criteria, perAnswer, s.getOverallComment(), s.getOverall());
        String title = (s.getTitle() == null || s.getTitle().isBlank()) ? s.getRole() : s.getTitle();
        return new SessionReport(s.getId(), s.getJdId(), title, s.getCompany(), s.getRole(), s.getLevel(),
                s.getInterviewType(), s.getDurationMin(), JdService.DATE_FMT.format(s.getCreatedAt()), score, qa);
    }
}
