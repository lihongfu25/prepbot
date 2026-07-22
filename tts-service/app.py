"""
edge-tts microservice — sinh TTS (mp3) từ text bằng Microsoft Edge neural voices.
Backend (Spring Boot) gọi POST /tts để thay thế Fish Audio.
"""
import io
import logging
import traceback

import edge_tts
from fastapi import FastAPI, HTTPException
from fastapi.responses import Response
from pydantic import BaseModel

logging.basicConfig(level=logging.INFO, format="%(asctime)s %(levelname)s %(message)s")
log = logging.getLogger("edge-tts")

app = FastAPI(title="edge-tts service", version="1.0.0")

DEFAULT_VOICE = "vi-VN-HoaiMyNeural"  # nữ; nam: vi-VN-NamMinhNeural


class TtsRequest(BaseModel):
    text: str
    voice: str | None = None
    rate: str | None = None    # ví dụ "+0%", "-10%"
    pitch: str | None = None   # ví dụ "+0Hz"


@app.get("/health")
def health():
    return {"ok": True}


@app.get("/selftest")
async def selftest():
    """Thử sinh 1 câu ngắn để lộ nguyên nhân thật (mạng, phiên bản edge-tts, ...).
    /health chỉ báo service sống; /selftest mới gọi thật đến Microsoft."""
    try:
        c = edge_tts.Communicate("Xin chào.", DEFAULT_VOICE)
        n = 0
        async for chunk in c.stream():
            if chunk["type"] == "audio":
                n += len(chunk["data"])
        return {"ok": n > 0, "bytes": n, "edge_tts": getattr(edge_tts, "__version__", "?")}
    except Exception as e:  # noqa: BLE001
        log.error("selftest FAILED: %s\n%s", e, traceback.format_exc())
        return {"ok": False, "error": f"{type(e).__name__}: {e}",
                "edge_tts": getattr(edge_tts, "__version__", "?")}


@app.post("/tts")
async def tts(req: TtsRequest):
    text = (req.text or "").strip()
    if not text:
        raise HTTPException(status_code=400, detail="text rỗng")

    voice = req.voice or DEFAULT_VOICE
    kwargs = {}
    if req.rate:
        kwargs["rate"] = req.rate
    if req.pitch:
        kwargs["pitch"] = req.pitch

    try:
        communicate = edge_tts.Communicate(text, voice, **kwargs)
        buf = io.BytesIO()
        async for chunk in communicate.stream():
            if chunk["type"] == "audio":
                buf.write(chunk["data"])
        audio = buf.getvalue()
    except Exception as e:  # noqa: BLE001
        # Log đầy đủ để chẩn đoán (thường: không có mạng ra Microsoft, hoặc edge-tts lỗi 403 token).
        log.error("edge-tts FAILED voice=%s len=%d: %s\n%s",
                  voice, len(text), e, traceback.format_exc())
        raise HTTPException(status_code=502, detail=f"edge-tts lỗi ({type(e).__name__}): {e}")

    if not audio:
        log.error("edge-tts trả về 0 byte cho voice=%s", voice)
        raise HTTPException(status_code=502, detail="Không tạo được audio (0 byte)")

    log.info("edge-tts OK voice=%s bytes=%d", voice, len(audio))
    return Response(content=audio, media_type="audio/mpeg")


@app.get("/voices")
async def voices(lang: str = "vi"):
    """Liệt kê giọng theo locale (mặc định tiếng Việt)."""
    all_voices = await edge_tts.list_voices()
    return [v for v in all_voices if v.get("Locale", "").lower().startswith(lang.lower())]
