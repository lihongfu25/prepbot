package com.jdinterview.service;

import com.jdinterview.dto.Dtos.*;
import com.jdinterview.model.InterviewSession;
import com.jdinterview.model.QaRecord;
import com.jdinterview.repository.InterviewSessionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class SessionService {

    private final InterviewSessionRepository repo;

    public SessionService(InterviewSessionRepository repo) {
        this.repo = repo;
    }

    @Transactional
    public InterviewSession save(SaveSessionRequest req) {
        InterviewSession s = new InterviewSession();
        s.setRole(req.role());
        s.setLevel(req.level());
        s.setInterviewType(req.interviewType());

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
    public List<InterviewSession> recent() {
        return repo.findTop20ByOrderByCreatedAtDesc();
    }

    @Transactional(readOnly = true)
    public InterviewSession get(Long id) {
        return repo.findById(id).orElseThrow(() -> new RuntimeException("Không tìm thấy session " + id));
    }
}
