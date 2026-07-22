package com.jdinterview.controller;

import com.jdinterview.dto.Dtos.*;
import com.jdinterview.service.JdService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class JdController {

    private final JdService jd;

    public JdController(JdService jd) {
        this.jd = jd;
    }

    @PostMapping("/jds")
    public JdView create(@Valid @RequestBody JdCreateRequest req,
                         @RequestAttribute(name = "authUserId", required = false) String userId) {
        return jd.create(req, requireUserId(userId));
    }

    /** Upload file JD (PDF/ảnh) -> AI tự map role/level/company/body để prefill form. */
    @PostMapping(value = "/jds/extract", consumes = "multipart/form-data")
    public JdExtract extract(@RequestParam("file") org.springframework.web.multipart.MultipartFile file) throws java.io.IOException {
        UploadGuard.requireDocument(file);
        return jd.extractFields(file.getBytes(), file.getContentType());
    }

    @GetMapping("/jds")
    public List<JdView> list(@RequestAttribute(name = "authUserId", required = false) String userId) {
        return jd.list(requireUserId(userId));
    }

    @GetMapping("/jds/{id}")
    public JdDetail detail(@PathVariable UUID id,
                           @RequestAttribute(name = "authUserId", required = false) String userId) {
        return jd.getDetail(id, requireUserId(userId));
    }

    /** Kiến thức của một JD cụ thể (gắn theo quan hệ + đúng chủ sở hữu). */
    @GetMapping("/jds/{id}/knowledge")
    public List<TopicView> knowledge(@PathVariable UUID id,
                                     @RequestAttribute(name = "authUserId", required = false) String userId) {
        return jd.knowledgeForJd(id, requireUserId(userId));
    }

    /** Kiểm tra độ phù hợp CV (user đăng nhập) <-> JD; lưu kết quả vào JD. */
    @PostMapping("/jds/{id}/match")
    public MatchResult match(@PathVariable UUID id,
                             @RequestAttribute(name = "authUserId", required = false) String userId) {
        return jd.match(id, requireUserId(userId));
    }

    @PatchMapping("/knowledge/concepts/{id}/toggle")
    public Map<String, Boolean> toggle(@PathVariable UUID id,
                                       @RequestAttribute(name = "authUserId", required = false) String userId) {
        jd.toggleConcept(id, requireUserId(userId));
        return Map.of("ok", true);
    }

    static UUID requireUserId(String userId) {
        if (userId == null || userId.isBlank())
            throw new IllegalArgumentException("Cần đăng nhập.");
        try {
            return UUID.fromString(userId);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Phiên đăng nhập không hợp lệ.");
        }
    }
}
