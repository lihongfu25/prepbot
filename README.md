# PrepBOT — JD-based mock interviews

Luyện phỏng vấn giọng nói với AI từ chính mô tả công việc (JD). Dán JD, hệ thống tổng hợp kiến thức cần ôn, tạo "phòng phỏng vấn", phỏng vấn bạn bằng hỏi–đáp giọng nói rồi chấm điểm và đánh giá chi tiết.

## Tính năng

- **JD → phòng phỏng vấn:** thêm JD (nhập tay hoặc upload file PDF/ảnh, AI tự bóc tách) sẽ đồng thời tạo một phòng phỏng vấn.
- **Tổng hợp kiến thức theo JD:** AI phân tích JD thành các chủ đề/khái niệm cần ôn kèm "kiến thức cốt lõi"; tick hoàn thành từng mục.
- **Phỏng vấn voice-to-voice:** AI đọc câu hỏi (TTS), bạn trả lời bằng micro; một lượt gộp STT + sinh câu hỏi tiếp theo trong một call để giữ nhịp.
- **Chấm điểm & báo cáo:** điểm theo tiêu chí (kỹ thuật, giải quyết vấn đề, giao tiếp, kinh nghiệm) + nhận xét từng câu, lưu lại để xem lại.
- **CV & độ phù hợp:** upload CV, chấm mức phù hợp CV ↔ JD, chỉ ra điểm còn thiếu.
- **Đa người dùng:** mọi dữ liệu (JD, phòng, CV, buổi phỏng vấn) gắn theo tài khoản đăng nhập.

## Kiến trúc

```
Angular 17 (SPA, nginx)  ──/api──▶  Spring Boot (Java 21)  ──▶  PostgreSQL
                                          │
                                          ├──▶  Google Gemini   (phân tích JD, hỏi, STT, chấm điểm)
                                          └──▶  edge-tts service (FastAPI, giọng tiếng Việt)
```

- **Frontend:** Angular 17 standalone + Signals, Tailwind CSS, lazy-load theo feature; nginx phục vụ tĩnh và reverse-proxy `/api` sang backend (cùng origin, không cần CORS ở prod).
- **Backend:** Spring Boot 3.3 (Java 21), JPA/Hibernate, WebClient. Không dùng Spring Security — tự xử lý auth bằng filter + token.
- **Database:** PostgreSQL. Khoá chính mọi bảng là **UUID**.
- **AI:** Gemini (đa phương thức: đọc PDF/ảnh/audio qua `inline_data`, controlled generation bằng `responseSchema`).
- **TTS:** microservice Python `edge-tts` (miễn phí, có giọng tiếng Việt); có thể đổi provider sang `fishaudio` hoặc `none` (frontend tự fallback giọng trình duyệt).
