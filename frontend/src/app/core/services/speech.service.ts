import { Injectable, signal } from '@angular/core';

/**
 * STT: Web Speech API (browser-native).
 * TTS: ưu tiên audio mp3 từ backend (Fish Audio); fallback SpeechSynthesis của trình duyệt.
 */
@Injectable({ providedIn: 'root' })
export class SpeechService {
  readonly sttSupported = typeof (window as any).SpeechRecognition !== 'undefined'
    || typeof (window as any).webkitSpeechRecognition !== 'undefined';

  readonly listening = signal(false);
  readonly partial = signal('');

  private recog: SpeechRecognition | null = null;
  private finalText = '';
  private audio: HTMLAudioElement | null = null;

  /* ---------------- STT ---------------- */
  startListening(lang = 'vi-VN'): void {
    if (!this.sttSupported) return;
    const Ctor = (window as any).SpeechRecognition || (window as any).webkitSpeechRecognition;
    this.recog = new Ctor();
    this.recog!.lang = lang;
    this.recog!.continuous = true;
    this.recog!.interimResults = true;
    this.finalText = '';
    this.partial.set('');

    this.recog!.onresult = (e: any) => {
      let interim = '';
      for (let i = e.resultIndex; i < e.results.length; i++) {
        const r = e.results[i];
        if (r.isFinal) this.finalText += r[0].transcript + ' ';
        else interim += r[0].transcript;
      }
      this.partial.set((this.finalText + interim).trim());
    };
    this.recog!.onend = () => {
      if (this.listening()) { try { this.recog!.start(); } catch { /* ignore */ } }
    };
    this.recog!.onerror = (e: any) => {
      if (e.error !== 'no-speech') console.warn('STT error', e.error);
    };

    this.listening.set(true);
    try { this.recog!.start(); } catch { /* ignore */ }
  }

  stopListening(): string {
    this.listening.set(false);
    try { this.recog?.stop(); } catch { /* ignore */ }
    return this.finalText.trim();
  }

  /* ---------------- TTS ---------------- */
  /** Phát audio blob từ backend. Trả Promise resolve khi nói xong. */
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

  /** Fallback: SpeechSynthesis trình duyệt. */
  speakBrowser(text: string, lang = 'vi-VN'): Promise<void> {
    return new Promise((resolve) => {
      if (!('speechSynthesis' in window)) return resolve();
      speechSynthesis.cancel();
      const u = new SpeechSynthesisUtterance(text);
      const voices = speechSynthesis.getVoices();
      const v = voices.find((x) => x.lang?.toLowerCase().startsWith('vi'))
        || voices.find((x) => x.lang?.toLowerCase().startsWith('en'));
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
