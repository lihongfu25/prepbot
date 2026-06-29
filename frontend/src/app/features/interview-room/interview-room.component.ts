import { Component, OnDestroy, OnInit, inject, signal, computed } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { NzButtonModule } from 'ng-zorro-antd/button';
import { NzStatisticModule } from 'ng-zorro-antd/statistic';
import { NzTimelineModule } from 'ng-zorro-antd/timeline';
import { NzInputModule } from 'ng-zorro-antd/input';
import { NzProgressModule } from 'ng-zorro-antd/progress';
import { NzMessageService } from 'ng-zorro-antd/message';

import { InterviewApiService } from '../../core/services/interview-api.service';
import { SessionStateService } from '../../core/services/session-state.service';
import { SpeechService } from '../../core/services/speech.service';
import { Turn } from '../../core/models/interview.models';

type Phase = 'preparing' | 'ai-speaking' | 'awaiting' | 'listening' | 'scoring';

@Component({
  selector: 'app-interview-room',
  standalone: true,
  imports: [
    CommonModule, FormsModule, NzButtonModule, NzStatisticModule,
    NzTimelineModule, NzInputModule, NzProgressModule,
  ],
  template: `
    <div class="grid lg:grid-cols-5 gap-5">
      <!-- transcript -->
      <div class="lg:col-span-3 bg-white dark:bg-slate-900 rounded-2xl border border-slate-200 dark:border-slate-800 shadow-sm flex flex-col" style="height:72vh">
        <div class="px-5 py-3 border-b border-slate-200 dark:border-slate-800 flex items-center justify-between">
          <h2 class="font-bold">📝 Transcript</h2>
          <span class="text-xs text-slate-400">Câu hỏi: {{ qIndex() }}</span>
        </div>
        <div class="flex-1 overflow-y-auto p-5 space-y-4" #scroll>
          <div *ngFor="let t of history()" class="flex" [class.justify-end]="t.role === 'user'">
            <div class="max-w-[85%] border rounded-2xl px-4 py-2.5 fade-in"
              [ngClass]="t.role === 'ai'
                ? 'bg-indigo-50 dark:bg-indigo-950/50 border-indigo-100 dark:border-indigo-900'
                : 'bg-emerald-50 dark:bg-emerald-950/50 border-emerald-100 dark:border-emerald-900'">
              <div class="text-[10px] font-semibold uppercase tracking-wide mb-0.5"
                [ngClass]="t.role === 'ai' ? 'text-indigo-500' : 'text-emerald-600'">
                {{ t.role === 'ai' ? '🤖 Interviewer' : '🙋 Bạn' }}
              </div>
              <div class="text-sm leading-relaxed whitespace-pre-wrap">{{ t.text }}</div>
            </div>
          </div>
        </div>
      </div>

      <!-- controls -->
      <div class="lg:col-span-2 space-y-4">
        <div class="bg-white dark:bg-slate-900 rounded-2xl border border-slate-200 dark:border-slate-800 p-5 shadow-sm text-center">
          <div class="text-xs text-slate-400 mb-1">Thời gian còn lại</div>
          <div class="text-4xl font-bold tabular-nums" [class.text-rose-500]="timeLeftMs() <= 30000">{{ clock() }}</div>
          <nz-progress [nzPercent]="timePct()" [nzShowInfo]="false" nzStrokeColor="#6366f1" class="mt-2 block"></nz-progress>
        </div>

        <div class="bg-white dark:bg-slate-900 rounded-2xl border border-slate-200 dark:border-slate-800 p-5 shadow-sm">
          <div class="text-center py-2">
            <div class="text-3xl mb-2">{{ phaseIcon() }}</div>
            <div class="text-sm font-medium text-slate-500">{{ phaseText() }}</div>
            <div *ngIf="phase() === 'ai-speaking' || phase() === 'listening'" class="flex justify-center mt-3 text-indigo-500">
              <div class="wave"><span></span><span></span><span></span><span></span><span></span><span></span><span></span></div>
            </div>
          </div>

          <div *ngIf="phase() === 'listening'" class="text-sm text-slate-400 italic bg-slate-50 dark:bg-slate-800 rounded-lg p-3 min-h-[44px]">
            {{ speech.partial() || '...' }}
          </div>

          <textarea *ngIf="!speech.sttSupported && phase() === 'awaiting'" nz-input rows="3"
            [(ngModel)]="manualAnswer" placeholder="Gõ câu trả lời..." class="mt-3"></textarea>

          <div class="flex items-center gap-2 mt-4">
            <button nz-button nzDanger nzType="primary" nzBlock nzSize="large"
              [disabled]="phase() !== 'awaiting' && phase() !== 'listening'"
              [class.mic-pulse]="phase() === 'listening'"
              (click)="onMic()">
              🎤 {{ phase() === 'listening' ? 'Đang nghe... (nhấn để dừng)' : 'Nhấn để trả lời' }}
            </button>
            <button *ngIf="!speech.sttSupported" nz-button nzType="primary" nzSize="large"
              [disabled]="phase() !== 'awaiting'" (click)="sendManual()">Gửi ✓</button>
          </div>

          <div class="flex items-center gap-2 mt-2">
            <button nz-button nzBlock (click)="replay()" [disabled]="!lastQuestion">🔊 Nghe lại</button>
            <button nz-button nzBlock (click)="skip()" [disabled]="phase() !== 'awaiting'">⏭ Bỏ qua</button>
          </div>
        </div>

        <button nz-button nzBlock nzSize="large" (click)="end('Bạn đã kết thúc phỏng vấn.')"
          class="!bg-slate-800 !text-white !border-slate-800">⏹ Kết thúc & Chấm điểm</button>
        <p class="text-[11px] text-center text-slate-400">Phỏng vấn tự kết thúc khi hết giờ.</p>
      </div>
    </div>
  `,
})
export class InterviewRoomComponent implements OnInit, OnDestroy {
  private api = inject(InterviewApiService);
  private state = inject(SessionStateService);
  private router = inject(Router);
  private msg = inject(NzMessageService);
  speech = inject(SpeechService);

  history = this.state.history;
  qIndex = signal(0);
  phase = signal<Phase>('preparing');
  lastQuestion = '';
  manualAnswer = '';

  private maxQuestions = 10;
  private endsAt = 0;
  private totalMs = 0;
  timeLeftMs = signal(0);
  private timer: any = null;

  clock = computed(() => {
    const ms = this.timeLeftMs();
    const m = Math.floor(ms / 60000), s = Math.floor((ms % 60000) / 1000);
    return `${m}:${String(s).padStart(2, '0')}`;
  });
  timePct = computed(() => (this.totalMs ? Math.round((this.timeLeftMs() / this.totalMs) * 100) : 0));

  phaseIcon = computed(() => ({ preparing: '🤖', 'ai-speaking': '🤖', awaiting: '🎤', listening: '🎙️', scoring: '⏳' }[this.phase()]));
  phaseText = computed(() => ({
    preparing: 'Đang chuẩn bị câu hỏi...', 'ai-speaking': 'AI đang nói...',
    awaiting: 'Đến lượt bạn trả lời', listening: 'Đang ghi âm câu trả lời', scoring: 'Đang chấm điểm...',
  }[this.phase()]));

  ngOnInit() {
    const cfg = this.state.config();
    if (!cfg) { this.router.navigate(['/jd']); return; }
    this.maxQuestions = cfg.durationMin <= 15 ? 8 : cfg.durationMin <= 20 ? 10 : 14;
    this.startTimer(cfg.durationMin);
    this.askNext(true);
  }

  ngOnDestroy() {
    clearInterval(this.timer);
    this.speech.stopAudio();
    this.speech.stopListening();
  }

  private startTimer(min: number) {
    this.totalMs = min * 60000;
    this.endsAt = Date.now() + this.totalMs;
    this.timeLeftMs.set(this.totalMs);
    this.timer = setInterval(() => {
      const left = Math.max(0, this.endsAt - Date.now());
      this.timeLeftMs.set(left);
      if (left <= 0) { clearInterval(this.timer); this.end('⏰ Hết giờ!'); }
    }, 250);
  }

  private async askNext(first = false) {
    if (this.qIndex() >= this.maxQuestions) { this.end('Đã hỏi đủ số câu.'); return; }
    this.phase.set('preparing');
    const cfg = this.state.config()!;
    this.api.nextQuestion({
      jd: cfg.jd, role: cfg.role, level: cfg.level, interviewType: cfg.interviewType,
      first, history: this.history(),
    }).subscribe({
      next: async (r) => {
        const q = r.question;
        this.qIndex.update((n) => n + 1);
        this.lastQuestion = q;
        this.state.addTurn({ role: 'ai', text: q });
        this.scrollDown();
        await this.speak(q);
        this.phase.set('awaiting');
      },
      error: (e) => { this.msg.error('Lỗi tạo câu hỏi: ' + errMsg(e)); this.phase.set('awaiting'); },
    });
  }

  private async speak(text: string) {
    this.phase.set('ai-speaking');
    try {
      const blob = await firstValue(this.api.tts(text));
      if (blob && blob.size > 0) await this.speech.speakBlob(blob);
      else await this.speech.speakBrowser(text);
    } catch {
      await this.speech.speakBrowser(text);
    }
  }

  onMic() {
    if (!this.speech.sttSupported) return;
    if (this.phase() === 'awaiting') {
      this.speech.startListening();
      this.phase.set('listening');
    } else if (this.phase() === 'listening') {
      const text = this.speech.stopListening();
      this.submit(text);
    }
  }

  sendManual() { this.submit(this.manualAnswer.trim()); this.manualAnswer = ''; }

  private submit(text: string) {
    if (!text) { this.msg.warning('Chưa nhận được câu trả lời.'); this.phase.set('awaiting'); return; }
    this.state.addTurn({ role: 'user', text });
    this.scrollDown();
    this.askNext(false);
  }

  replay() { if (this.lastQuestion) this.speak(this.lastQuestion); }

  skip() {
    this.state.addTurn({ role: 'user', text: '(Bỏ qua câu hỏi)' });
    this.askNext(false);
  }

  async end(reason: string) {
    if (this.phase() === 'scoring') return;
    clearInterval(this.timer);
    this.speech.stopAudio();
    if (this.phase() === 'listening') {
      const t = this.speech.stopListening();
      if (t) this.state.addTurn({ role: 'user', text: t });
    }
    const pairs = this.state.qaPairs();
    if (pairs.length === 0) { this.msg.warning('Chưa có câu trả lời để chấm điểm.'); this.router.navigate(['/jd']); return; }

    this.phase.set('scoring');
    const cfg = this.state.config()!;
    this.api.score({ role: cfg.role, level: cfg.level, qa: pairs }).subscribe({
      next: (s) => {
        this.state.score.set(s);
        // lưu lịch sử (không chặn điều hướng nếu lỗi DB)
        this.api.saveSession({ role: cfg.role, level: cfg.level, interviewType: cfg.interviewType, qa: pairs, score: s })
          .subscribe({ error: () => {} });
        this.router.navigate(['/report']);
      },
      error: (e) => { this.msg.error('Lỗi chấm điểm: ' + errMsg(e)); this.phase.set('awaiting'); },
    });
  }

  private scrollDown() {
    setTimeout(() => {
      const el = document.querySelector('[style*="72vh"] .overflow-y-auto') as HTMLElement | null;
      if (el) el.scrollTop = el.scrollHeight;
    }, 50);
  }
}

function firstValue<T>(obs: { subscribe: Function }): Promise<T> {
  return new Promise((resolve, reject) => {
    let done = false;
    (obs as any).subscribe({
      next: (v: T) => { done = true; resolve(v); },
      error: (e: any) => reject(e),
      complete: () => { if (!done) resolve(undefined as any); },
    });
  });
}

function errMsg(e: any): string {
  return e?.error?.error || e?.error?.message || e?.message || 'Không xác định';
}
