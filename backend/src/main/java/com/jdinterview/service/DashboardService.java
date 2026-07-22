package com.jdinterview.service;

import com.jdinterview.dto.Dtos.*;
import com.jdinterview.model.InterviewSession;
import com.jdinterview.repository.InterviewSessionRepository;
import com.jdinterview.repository.JobDescriptionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class DashboardService {

    private final JobDescriptionRepository jdRepo;
    private final InterviewSessionRepository sessionRepo;
    private final JdService jdService;
    private final SessionService sessionService;

    public DashboardService(JobDescriptionRepository jdRepo, InterviewSessionRepository sessionRepo,
                            JdService jdService, SessionService sessionService) {
        this.jdRepo = jdRepo;
        this.sessionRepo = sessionRepo;
        this.jdService = jdService;
        this.sessionService = sessionService;
    }

    @Transactional(readOnly = true)
    public DashboardResponse build(UUID userId) {
        long jdCount = jdRepo.countByOwnerId(userId);
        long interviewCount = sessionRepo.countByOwnerId(userId);

        // điểm trung bình (thang /10) của các buổi đã chấm (của user)
        List<InterviewSession> done = sessionRepo.findTop20ByOwnerIdOrderByCreatedAtDesc(userId).stream()
                .filter(s -> "done".equalsIgnoreCase(s.getStatus())).toList();
        String avg = "0.0";
        if (!done.isEmpty()) {
            double a = done.stream().mapToInt(InterviewSession::getOverall).average().orElse(0) / 10.0;
            avg = String.format(java.util.Locale.US, "%.1f", a);
        }

        int topicsToReview = jdService.conceptsToReviewCount(userId);

        List<JdView> recentJds = jdService.list(userId).stream().limit(4).toList();
        List<InterviewListItem> recentInterviews = sessionService.list(userId).stream().limit(3).toList();

        return new DashboardResponse((int) jdCount, (int) interviewCount, avg,
                topicsToReview, recentJds, recentInterviews);
    }
}
