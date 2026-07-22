package com.jdinterview.controller;

import com.jdinterview.dto.Dtos.*;
import com.jdinterview.service.DashboardService;
import com.jdinterview.service.SessionService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class DashboardController {

    private final DashboardService dashboard;
    private final SessionService sessions;

    public DashboardController(DashboardService dashboard, SessionService sessions) {
        this.dashboard = dashboard;
        this.sessions = sessions;
    }

    @GetMapping("/dashboard")
    public DashboardResponse dashboard(@RequestAttribute(name = "authUserId", required = false) String userId) {
        return dashboard.build(JdController.requireUserId(userId));
    }

    /** Danh sách buổi phỏng vấn của user (màn hình Interviews). */
    @GetMapping("/interviews")
    public List<InterviewListItem> interviews(@RequestAttribute(name = "authUserId", required = false) String userId) {
        return sessions.list(JdController.requireUserId(userId));
    }
}
