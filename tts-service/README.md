# edge-tts service

Microservice sinh TTS (mp3) bằng [edge-tts](https://github.com/rany2/edge-tts) — neural voices của Microsoft Edge, **miễn phí**, có tiếng Việt.
Backend (Spring Boot) gọi `POST /tts` để thay Fish Audio.

## Chạy local
```bash
cd tts-service
pip install -r requirements.txt
uvicorn app:app --host 0.0.0.0 --port 8001
```

## Chạy bằng Docker
```bash
docker build -t jdinterview-tts .
docker run -p 8001:8001 jdinterview-tts
# hoặc: docker compose up tts  (từ gốc repo)
```

## API
| Method | Path | Mô tả |
|---|---|---|
| POST | `/tts` | `{ "text": "...", "voice"?: "vi-VN-HoaiMyNeural", "rate"?: "+0%", "pitch"?: "+0Hz" }` → `audio/mpeg` |
| GET | `/voices?lang=vi` | Danh sách giọng theo locale |
| GET | `/health` | Health check |

Giọng tiếng Việt: `vi-VN-HoaiMyNeural` (nữ), `vi-VN-NamMinhNeural` (nam).

> Lưu ý: edge-tts dùng endpoint không chính thức của Microsoft (miễn phí, không cần key) — phù hợp demo; production nên cân nhắc Gemini TTS / Azure TTS chính thức.
