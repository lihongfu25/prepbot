package com.jdinterview.service.stt;

/**
 * Interface STT để dễ swap provider (Gemini / Whisper / Google Cloud Speech...).
 */
public interface SttService {

    /** @return transcript; chuỗi rỗng nếu không nhận được nội dung. */
    String transcribe(byte[] audio, String mimeType, String lang);

    String provider();
}
