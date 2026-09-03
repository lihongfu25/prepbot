import { Injectable, signal } from '@angular/core';

/**
 * STT: ghi âm bằng MediaRecorder rồi gửi audio về backend (Gemini) để chuyển thành text.
 * TTS: ưu tiên audio mp3 từ backend (Fish Audio); fallback SpeechSynthesis của trình duyệt.
 */
@Injectable({ providedIn: 'root' })
export class SpeechService {
  readonly recordingSupported =
    typeof navigator !== 'undefined' &&
    !!navigator.mediaDevices?.getUserMedia &&
    typeof (window as any).MediaRecorder !== 'undefined';

  readonly recording = signal(false);

  private mediaRecorder: MediaRecorder | null = null;
  private stream: MediaStream | null = null;
  private chunks: Blob[] = [];
  private mime = 'audio/webm';
  private audio: HTMLAudioElement | null = null;

  /* ---------------- STT (record) ---------------- */

  /** Chọn định dạng ghi âm mà trình duyệt hỗ trợ (và Gemini đọc được). */
  private pickMime(): string {
    const candidates = [
      'audio/webm;codecs=opus',
      'audio/webm',
      'audio/ogg;codecs=opus',
      'audio/mp4',
    ];
    const MR: any = (window as any).MediaRecorder;
    for (const c of candidates) {
      if (MR?.isTypeSupported?.(c)) return c;
    }
    return '';
  }

  async startRecording(): Promise<void> {
    if (!this.recordingSupported) throw new Error('Trình duyệt không hỗ trợ ghi âm.');
    this.stream = await navigator.mediaDevices.getUserMedia({ audio: true });
    const type = this.pickMime();
    this.mediaRecorder = type ? new MediaRecorder(this.stream, { mimeType: type }) : new MediaRecorder(this.stream);
    this.mime = this.mediaRecorder.mimeType || type || 'audio/webm';
    this.chunks = [];
    this.mediaRecorder.ondataavailable = (e) => { if (e.data.size > 0) this.chunks.push(e.data); };
    this.mediaRecorder.start();
    this.recording.set(true);
  }

  /** Dừng ghi âm và trả về audio blob + mime. */
  stopRecording(): Promise<{ blob: Blob; mime: string } | null> {
    return new Promise((resolve) => {
      const mr = this.mediaRecorder;
      if (!mr || mr.state === 'inactive') { this.cleanupStream(); this.recording.set(false); return resolve(null); }
      mr.onstop = () => {
        const blob = new Blob(this.chunks, { type: this.mime });
        this.cleanupStream();
        this.recording.set(false);
        resolve(blob.size > 0 ? { blob, mime: this.mime } : null);
      };
      try { mr.stop(); } catch { this.cleanupStream(); this.recording.set(false); resolve(null); }
    });
  }

  /** Hủy ghi âm (không lấy kết quả). */
  cancelRecording(): void {
    try { this.mediaRecorder?.stop(); } catch { /* ignore */ }
    this.cleanupStream();
    this.recording.set(false);
  }

  private cleanupStream(): void {
    try { this.stream?.getTracks().forEach((t) => t.stop()); } catch { /* ignore */ }
    this.stream = null;
    this.mediaRecorder = null;
  }

  /* ---------------- TTS ---------------- */
  speakBlob(blob: Blob): Promise<void> {
    return new Promise((resolve) => {
      this.stopAudio();
      const url = URL.createObjectURL(blob);
      this.audio = new Audio(url);
      this.audio.onended = () => { URL.revokeObjectURL(url); resolve(); };
      this.audio.onerror = () => { URL.revokeObjectURL(url); resolve(); };
      this.audio.play().catch(() => resolve());
    });
  }

  speakBrowser(text: string, lang = 'vi-VN'): Promise<void> {
    return new Promise((resolve) => {
      if (!('speechSynthesis' in window)) return resolve();
      speechSynthesis.cancel();
      const u = new SpeechSynthesisUtterance(text);
      const voices = speechSynthesis.getVoices();
      const targetLangPrefix = lang.split('-')[0].toLowerCase();
      let v = voices.find((x) => x.lang?.toLowerCase().startsWith(targetLangPrefix));
      if (!v) {
        v = voices.find((x) => x.lang?.toLowerCase().startsWith('vi'))
          || voices.find((x) => x.lang?.toLowerCase().startsWith('en'));
      }
      if (v) u.voice = v;
      u.lang = v?.lang || lang;
      u.onend = () => resolve();
      u.onerror = () => resolve();
      speechSynthesis.speak(u);
    });
  }

  stopAudio(): void {
    try { this.audio?.pause(); } catch { /* ignore */ }
    try { speechSynthesis.cancel(); } catch { /* ignore */ }
  }
}
