package com.jdinterview.controller;

import org.springframework.web.multipart.MultipartFile;

import java.util.Set;

/** Whitelist MIME cho file upload — chặn content-type lạ trước khi gửi sang AI. */
final class UploadGuard {

    /** JD / CV: PDF hoặc ảnh. */
    private static final Set<String> DOCUMENT_TYPES = Set.of(
            "application/pdf", "image/png", "image/jpeg", "image/webp");

    private UploadGuard() {}

    static void requireDocument(MultipartFile file) {
        if (file == null || file.isEmpty())
            throw new IllegalArgumentException("Chưa chọn file.");
        String mime = norm(file.getContentType());
        if (!DOCUMENT_TYPES.contains(mime))
            throw new IllegalArgumentException("Chỉ hỗ trợ file PDF hoặc ảnh (PNG/JPG/WebP).");
    }

    /** Audio ghi âm từ trình duyệt: audio/* hoặc video/webm (MediaRecorder trên Chrome). */
    static void requireAudio(MultipartFile file) {
        if (file == null || file.isEmpty()) return; // audio rỗng đã được xử lý riêng ở controller
        String mime = norm(file.getContentType());
        if (!mime.startsWith("audio/") && !mime.equals("video/webm"))
            throw new IllegalArgumentException("File audio không hợp lệ.");
    }

    private static String norm(String mime) {
        if (mime == null) return "";
        int i = mime.indexOf(';'); // bỏ tham số như ";codecs=opus"
        return (i < 0 ? mime : mime.substring(0, i)).trim().toLowerCase();
    }
}
