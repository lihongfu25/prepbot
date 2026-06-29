# JD → Interview AI

Ứng dụng web luyện phỏng vấn **voice-to-voice**: nhập JD → AI tạo study notes → vào phòng phỏng vấn nói chuyện với AI (AI đào sâu theo câu trả lời) → AI chấm điểm theo 4 tiêu chí có trọng số.

Full-stack đúng tech stack đã chốt:

| Layer | Công nghệ |
|---|---|
| Frontend | Angular 17 (standalone, signals) + Ng Zorro + Tailwind |
| Backend | Spring Boot 3 (REST, WebClient reactive) |
| AI/LLM | Google Gemini 2.5 Flash |
| TTS | Fish Audio S2.1 (interface swappable) → fallback giọng trình duyệt |
| STT | Web Speech API (browser-native) |
| Database | Supabase (Postgres) qua Spring Data JPA |

> `prototype/` chứa bản demo 1 file HTML chạy nhanh không cần backend. Bản full-stack nằm ở `backend/` và `frontend/`.

---

## 1. Backend (Spring Boot)

Yêu cầu: **JDK 21**, Maven.

```bash
cd backend

# cấu hình biến môi trường (xem backend/.env.example)
export GEMINI_API_KEY="AIza..."            # bắt buộc — lấy ở https://aistudio.google.com/apikey
export SUPABASE_DB_URL="jdbc:postgresql://db.xxxx.supabase.co:5432/postgres"
export SUPABASE_DB_USER="postgres"
export SUPABASE_DB_PASSWORD="..."
export FISH_AUDIO_API_KEY=""               # tuỳ chọn; bỏ trống = dùng giọng trình duyệt
export CORS_ORIGINS="http://localhost:4200"

./mvnw spring-boot:run        # hoặc: mvn spring-boot:run
```

Chạy ở `http://localhost:8080`. Bảng `interview_session`, `qa_record` tự tạo khi khởi động (ddl-auto=update).

### API

| Method | Endpoint | Mô tả |
|---|---|---|
| POST | `/api/analyze` | Phân tích JD → study plan |
| POST | `/api/next-question` | Sinh câu hỏi / follow-up theo lịch sử |
| POST | `/api/score` | Chấm điểm có trọng số toàn buổi |
| POST | `/api/tts` | Text → audio mp3 (204 nếu không cấu hình TTS) |
| POST/GET | `/api/sessions` | Lưu / liệt kê lịch sử phỏng vấn |

### Đổi nhà cung cấp TTS

Fish Audio free tier hết hạn **24/07/2026**. Khi đó chỉ cần tạo class mới `implements TtsService`
(trong `service/tts/`) và đặt `app.tts.provider` tương ứng — phần còn lại không phải sửa.

---

## 2. Frontend (Angular)

Yêu cầu: **Node 18+**.

```bash
cd frontend
npm install
npm start                      # http://localhost:4200
```

Cấu hình URL backend trong `src/environments/environment.ts` (`apiBaseUrl`).

Build production: `npm run build` → deploy `dist/` lên Vercel (frontend) và backend lên Render/Railway/Fly.

---

## 3. Luồng hoạt động

1. **JD Input** — nhập JD + role/level/loại + thời lượng (15–30 phút). Gemini trả về chủ đề trọng tâm, câu hỏi thường gặp, tài nguyên ôn tập.
2. **Interview Room** — AI hỏi (TTS đọc), bạn nhấn mic trả lời (STT). AI đọc lịch sử hội thoại để **follow-up khai thác chính câu trả lời trước đó**. Có timer đếm ngược, transcript live, waveform. Tự kết thúc khi hết giờ.
3. **Report** — Gemini chấm 4 tiêu chí: chuyên môn (35%), giải quyết vấn đề (25%), giao tiếp (20%), kinh nghiệm (20%). Backend tính **điểm trung bình có trọng số**, hiển thị radar + nhận xét từng câu, lưu Supabase.

## Lưu ý

- **Web Speech API** (STT) chạy tốt nhất trên Chrome/Edge. Trình duyệt khác sẽ tự hiện ô gõ tay.
- Tailwind đã tắt `preflight` để không xung đột CSS với Ng Zorro.
- Gemini key đặt ở **backend** (không lộ ra client).
