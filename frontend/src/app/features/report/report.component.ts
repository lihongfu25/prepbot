import { AfterViewInit, Component, ElementRef, ViewChild, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { Router } from '@angular/router';
import { NzButtonModule } from 'ng-zorro-antd/button';
import { NzResultModule } from 'ng-zorro-antd/result';
import { NzProgressModule } from 'ng-zorro-antd/progress';

import { SessionStateService } from '../../core/services/session-state.service';
import { CRITERIA_LABELS, CRITERIA_WEIGHTS, ScoreResponse } from '../../core/models/interview.models';

@Component({
  selector: 'app-report',
  standalone: true,
  imports: [CommonModule, NzButtonModule, NzResultModule, NzProgressModule],
  template: `
    <div *ngIf="score() as s; else empty" class="space-y-5">
      <!-- overall -->
      <div class="bg-white dark:bg-slate-900 rounded-2xl border border-slate-200 dark:border-slate-800 p-6 shadow-sm grid md:grid-cols-3 gap-6 items-center">
        <div class="text-center md:border-r border-slate-200 dark:border-slate-800">
          <div class="text-xs text-slate-400 mb-1">Điểm trung bình</div>
          <div class="text-6xl font-extrabold bg-gradient-to-br from-indigo-500 to-violet-600 bg-clip-text text-transparent">{{ s.overall }}</div>
          <div class="text-xs text-slate-400">/ 100</div>
          <span class="mt-2 inline-block px-3 py-1 rounded-full text-xs font-semibold" [ngClass]="verdictClass(s.overall)">{{ verdict(s.overall) }}</span>
        </div>
        <div class="md:col-span-2">
          <h3 class="font-semibold text-sm mb-2">Nhận xét tổng quan</h3>
          <p class="text-sm text-slate-500 leading-relaxed">{{ s.overallComment }}</p>
        </div>
      </div>

      <div class="grid lg:grid-cols-2 gap-5">
        <!-- radar + criteria -->
        <div class="bg-white dark:bg-slate-900 rounded-2xl border border-slate-200 dark:border-slate-800 p-5 shadow-sm">
          <h3 class="font-bold mb-3">Đánh giá theo tiêu chí (có trọng số)</h3>
          <div class="flex justify-center"><canvas #radar width="320" height="320"></canvas></div>
          <div class="space-y-3 mt-4">
            <div *ngFor="let c of s.criteria">
              <div class="flex justify-between text-sm mb-1">
                <span class="font-medium">{{ label(c.key) }} <span class="text-slate-400 text-xs">·{{ weight(c.key) }}%</span></span>
                <span class="font-semibold">{{ c.score }}</span>
              </div>
              <nz-progress [nzPercent]="c.score" [nzShowInfo]="false" [nzStrokeColor]="barColor(c.score)"></nz-progress>
              <p *ngIf="c.comment" class="text-xs text-slate-400 mt-1">{{ c.comment }}</p>
            </div>
          </div>
        </div>

        <!-- per answer -->
        <div class="bg-white dark:bg-slate-900 rounded-2xl border border-slate-200 dark:border-slate-800 p-5 shadow-sm">
          <h3 class="font-bold mb-3">Nhận xét từng câu trả lời</h3>
          <div class="space-y-3 max-h-[420px] overflow-y-auto pr-1">
            <div *ngFor="let p of s.perAnswer; let i = index" class="border border-slate-200 dark:border-slate-700 rounded-xl p-3">
              <div class="flex justify-between items-start gap-2 mb-1">
                <span class="text-xs font-semibold text-slate-400">Câu {{ p.index }}</span>
                <span class="text-sm font-bold" [ngClass]="textColor(p.score)">{{ p.score }}/100</span>
              </div>
              <p *ngIf="qaFor(i) as qa" class="text-xs text-slate-500 mb-1"><b>Hỏi:</b> {{ qa.question }}</p>
              <p class="text-sm">{{ p.feedback }}</p>
            </div>
          </div>
        </div>
      </div>

      <div class="flex gap-3 justify-center">
        <button nz-button nzType="primary" nzSize="large" (click)="retry()">↻ Phỏng vấn lại</button>
        <button nz-button nzSize="large" (click)="newJd()">JD mới</button>
      </div>
    </div>

    <ng-template #empty>
      <nz-result nzStatus="info" nzTitle="Chưa có kết quả phỏng vấn"
        nzSubTitle="Hãy thực hiện một buổi phỏng vấn trước.">
        <div nz-result-extra>
          <button nz-button nzType="primary" (click)="newJd()">Bắt đầu</button>
        </div>
      </nz-result>
    </ng-template>
  `,
})
export class ReportComponent implements AfterViewInit {
  private state = inject(SessionStateService);
  private router = inject(Router);
  @ViewChild('radar') radarRef?: ElementRef<HTMLCanvasElement>;

  score = this.state.score;
  private pairs = this.state.qaPairs();

  ngAfterViewInit() {
    const s = this.score();
    if (s && this.radarRef) this.drawRadar(s);
  }

  qaFor(i: number) { return this.pairs[i]; }
  label(key: string) { return CRITERIA_LABELS[key] || key; }
  weight(key: string) { return Math.round((CRITERIA_WEIGHTS[key] || 0) * 100); }

  verdict(v: number) { return v >= 80 ? 'Xuất sắc' : v >= 65 ? 'Đạt' : v >= 50 ? 'Cần cải thiện' : 'Chưa đạt'; }
  verdictClass(v: number) {
    return v >= 80 ? 'bg-emerald-100 text-emerald-700'
      : v >= 65 ? 'bg-indigo-100 text-indigo-700'
      : v >= 50 ? 'bg-amber-100 text-amber-700' : 'bg-rose-100 text-rose-700';
  }
  barColor(v: number) { return v >= 65 ? '#10b981' : v >= 50 ? '#f59e0b' : '#f43f5e'; }
  textColor(v: number) { return v >= 65 ? 'text-emerald-500' : v >= 50 ? 'text-amber-500' : 'text-rose-500'; }

  retry() { this.state.resetConversation(); this.router.navigate(['/interview']); }
  newJd() { this.router.navigate(['/jd']); }

  private drawRadar(s: ScoreResponse) {
    const cv = this.radarRef!.nativeElement;
    const ctx = cv.getContext('2d')!;
    const W = cv.width, H = cv.height, cx = W / 2, cy = H / 2, R = 120;
    const items = s.criteria.length ? s.criteria : [];
    const n = items.length || 4;
    ctx.clearRect(0, 0, W, H);
    const dark = document.documentElement.classList.contains('dark');
    const grid = dark ? 'rgba(148,163,184,.25)' : 'rgba(100,116,139,.25)';
    const txt = dark ? '#cbd5e1' : '#475569';

    for (let ring = 1; ring <= 4; ring++) {
      ctx.beginPath();
      for (let i = 0; i <= n; i++) {
        const a = (Math.PI * 2 * i) / n - Math.PI / 2, r = (R * ring) / 4;
        const x = cx + r * Math.cos(a), y = cy + r * Math.sin(a);
        i === 0 ? ctx.moveTo(x, y) : ctx.lineTo(x, y);
      }
      ctx.strokeStyle = grid; ctx.stroke();
    }
    ctx.fillStyle = txt; ctx.font = '11px Inter'; ctx.textAlign = 'center';
    items.forEach((c, i) => {
      const a = (Math.PI * 2 * i) / n - Math.PI / 2;
      const x = cx + R * Math.cos(a), y = cy + R * Math.sin(a);
      ctx.beginPath(); ctx.moveTo(cx, cy); ctx.lineTo(x, y); ctx.strokeStyle = grid; ctx.stroke();
      const lx = cx + (R + 22) * Math.cos(a), ly = cy + (R + 22) * Math.sin(a);
      const words = (CRITERIA_LABELS[c.key] || c.key).split(' ');
      ctx.fillText(words.slice(0, 2).join(' '), lx, ly - (words.length > 2 ? 6 : 0));
      if (words.length > 2) ctx.fillText(words.slice(2).join(' '), lx, ly + 7);
    });
    ctx.beginPath();
    items.forEach((c, i) => {
      const a = (Math.PI * 2 * i) / n - Math.PI / 2, r = R * (c.score / 100);
      const x = cx + r * Math.cos(a), y = cy + r * Math.sin(a);
      i === 0 ? ctx.moveTo(x, y) : ctx.lineTo(x, y);
    });
    ctx.closePath();
    ctx.fillStyle = 'rgba(99,102,241,.25)'; ctx.fill();
    ctx.strokeStyle = '#6366f1'; ctx.lineWidth = 2; ctx.stroke();
    items.forEach((c, i) => {
      const a = (Math.PI * 2 * i) / n - Math.PI / 2, r = R * (c.score / 100);
      ctx.beginPath(); ctx.arc(cx + r * Math.cos(a), cy + r * Math.sin(a), 3, 0, 7);
      ctx.fillStyle = '#6366f1'; ctx.fill();
    });
  }
}
