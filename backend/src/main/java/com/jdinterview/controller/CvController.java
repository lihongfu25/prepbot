package com.jdinterview.controller;

import com.jdinterview.dto.Dtos.*;
import com.jdinterview.service.CvService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

@RestController
@RequestMapping("/api/cv")
public class CvController {

    private final CvService cv;

    public CvController(CvService cv) {
        this.cv = cv;
    }

    /** Upload CV (PDF/ảnh) -> AI đọc & lưu theo user đăng nhập. */
    @PostMapping(consumes = "multipart/form-data")
    public CvView upload(@RequestParam("file") MultipartFile file,
                         @RequestAttribute(name = "authUserId", required = false) String userId) throws IOException {
        UploadGuard.requireDocument(file);
        return cv.upload(JdController.requireUserId(userId), file.getBytes(), file.getContentType(), file.getOriginalFilename());
    }

    /** CV hiện tại của user (204 nếu chưa có). */
    @GetMapping
    public ResponseEntity<CvView> current(@RequestAttribute(name = "authUserId", required = false) String userId) {
        CvView v = cv.current(JdController.requireUserId(userId));
        return v == null ? ResponseEntity.noContent().build() : ResponseEntity.ok(v);
    }
}
