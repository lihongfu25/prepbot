import { Injectable, signal } from '@angular/core';
import { AnalyzeRequest, ScoreResponse, StudyPlan, Turn, QaPair } from '../models/interview.models';

/**
 * State dùng chung giữa 3 màn hình (signals).
 */
@Injectable({ providedIn: 'root' })
export class SessionStateService {
  // cấu hình buổi phỏng vấn
  readonly config = signal<AnalyzeRequest | null>(null);
  readonly study = signal<StudyPlan | null>(null);
  readonly jdId = signal<string | null>(null);   // JD đang phỏng vấn (UUID; để lưu session & phỏng vấn lại)

  // hội thoại
  readonly history = signal<Turn[]>([]);
  readonly score = signal<ScoreResponse | null>(null);

  // dark mode
  readonly dark = signal(false);

  constructor() {
    try {
      this.dark.set(localStorage.getItem('jdai_dark') === '1');
      this.applyDark();
    } catch { /* ignore */ }
  }

  setConfig(c: AnalyzeRequest) { this.config.set(c); }
  setStudy(s: StudyPlan) { this.study.set(s); }

  resetConversation() {
    this.history.set([]);
    this.score.set(null);
  }

  addTurn(t: Turn) { this.history.update((h) => [...h, t]); }

  /** Ghép câu hỏi AI với câu trả lời user kế tiếp thành cặp Q&A. */
  qaPairs(): QaPair[] {
    const h = this.history();
    const pairs: QaPair[] = [];
    for (let i = 0; i < h.length; i++) {
      if (h[i].role === 'ai' && h[i + 1]?.role === 'user' && h[i + 1].text !== '(Bỏ qua câu hỏi)') {
        pairs.push({ question: h[i].text, answer: h[i + 1].text });
      }
    }
    return pairs;
  }

  toggleDark() {
    this.dark.update((d) => !d);
    this.applyDark();
    try { localStorage.setItem('jdai_dark', this.dark() ? '1' : '0'); } catch { /* ignore */ }
  }

  private applyDark() {
    const el = document.documentElement;
    this.dark() ? el.classList.add('dark') : el.classList.remove('dark');
  }
}
