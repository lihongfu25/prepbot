import { Component, DestroyRef, OnInit, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { CommonModule } from '@angular/common';
import { ActivatedRoute, Router, RouterModule } from '@angular/router';
import { DomSanitizer, SafeHtml } from '@angular/platform-browser';

import { SessionStateService } from '../../core/services/session-state.service';
import { InterviewApiService } from '../../core/services/interview-api.service';
import { AuthService } from '../../core/services/auth.service';
import { CRITERIA_LABELS, CRITERIA_WEIGHTS, ScoreResponse, QaPair, Turn } from '../../core/models/interview.models';

interface ReportMeta {
  role?: string;
  level?: string;
  interviewType?: string;
  durationMin?: number | null;
}

@Component({
  selector: 'app-report',
  standalone: true,
  imports: [CommonModule, RouterModule],
  templateUrl: './report.component.html',
})
export class ReportComponent implements OnInit {
  private state = inject(SessionStateService);
  private destroyRef = inject(DestroyRef);
  private router = inject(Router);
  private route = inject(ActivatedRoute);
  private api = inject(InterviewApiService);
  private sanitizer = inject(DomSanitizer);
  initials = inject(AuthService).initials;

  // Nguồn dữ liệu: mặc định lấy từ buổi vừa thực hiện (in-memory);
  // nếu vào /report/:id thì tải lại buổi đã lưu từ backend.
  score = signal<ScoreResponse | null>(this.state.score());
  pairs = signal<QaPair[]>(this.state.qaPairs());
  history = signal<Turn[]>(this.state.history());
  private cfg = signal<ReportMeta | null>(this.fromConfig());
  jdId = signal<string | null>(this.state.jdId());

  openQ = signal(0);
  transcriptOpen = signal(false);
  loading = signal(true);

  ngOnInit() {
    const idParam = this.route.snapshot.paramMap.get('id');
    if (idParam) {
      const id = idParam;
      this.api.sessionReport(id).pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
        next: (r) => {
          this.score.set(r.score);
          this.pairs.set(r.qa || []);
          this.history.set(this.toTurns(r.qa || []));
          this.cfg.set({ role: r.role || r.title, level: r.level, interviewType: r.interviewType, durationMin: r.durationMin });
          this.jdId.set(r.jdId);
          this.loading.set(false);
        },
        error: () => this.router.navigate(['/interviews']),
      });
    } else if (this.score()) {
      // Vừa phỏng vấn xong -> dữ liệu đã có sẵn in-memory.
      this.loading.set(false);
    } else {
      // Không có dữ liệu để hiển thị.
      this.router.navigate(['/interviews']);
    }
  }

  private fromConfig(): ReportMeta | null {
    const c = this.state.config();
    return c ? { role: c.role, level: c.level, interviewType: c.interviewType, durationMin: c.durationMin } : null;
  }

  private toTurns(qa: QaPair[]): Turn[] {
    const t: Turn[] = [];
    for (const p of qa) {
      t.push({ role: 'ai', text: p.question });
      t.push({ role: 'user', text: p.answer });
    }
    return t;
  }

  toggleQ(i: number) {
    this.openQ.set(this.openQ() === i ? -1 : i);
  }

  jdTitle = computed(() => this.cfg()?.role || 'Buổi phỏng vấn');
  jdLogo = computed(() => (this.cfg()?.role || 'AI').trim().charAt(0).toUpperCase() || 'A');
  jdSubtitle = computed(() => {
    const parts = [this.cfg()?.level, `${this.pairs().length} câu hỏi`].filter(Boolean);
    return parts.join(' • ');
  });

  label(key: string) { return CRITERIA_LABELS[key] || key; }
  weight(key: string) { return Math.round((CRITERIA_WEIGHTS[key] || 0) * 100); }

  verdict() {
    const v = this.score()?.overall ?? 0;
    return v >= 80 ? 'Xuất sắc' : v >= 65 ? 'Đạt yêu cầu' : v >= 50 ? 'Cần cải thiện' : 'Chưa đạt';
  }
  verdictBadge() {
    const v = this.score()?.overall ?? 0;
    const [bg, c] = v >= 80 ? ['#eafaf1', '#16a34a'] : v >= 65 ? ['#eef0ff', '#4f46e5'] : v >= 50 ? ['#fff4e5', '#c2680c'] : ['#fdeef2', '#e11d69'];
    return `background:${bg};color:${c};`;
  }
  barColor(v: number) { return v >= 80 ? '#16a34a' : v >= 65 ? '#ea7317' : v >= 50 ? '#ea7317' : '#e11d69'; }
  ringColor() {
    const v = this.score()?.overall ?? 0;
    return v >= 65 ? '#16a34a' : v >= 50 ? '#ea7317' : '#e11d69';
  }
  ringDash() {
    const circ = 2 * Math.PI * 58;
    const v = this.score()?.overall ?? 0;
    return `${((circ * v) / 100).toFixed(1)} ${circ.toFixed(1)}`;
  }

  scoreStyle(v: number) {
    const c = v >= 80 ? '#16a34a' : v >= 65 ? '#ea7317' : '#e11d69';
    const bg = v >= 80 ? '#eafaf1' : v >= 65 ? '#fdf0e7' : '#fdeef2';
    return `width:46px;height:46px;border-radius:12px;background:${bg};color:${c};display:flex;align-items:center;justify-content:center;font-weight:800;font-size:15px;flex:0 0 46px;`;
  }

  heroStats = computed(() => {
    const s = this.score();
    if (!s) return [];
    const tech = s.criteria.find((c) => c.key === 'technical')?.score;
    const comm = s.criteria.find((c) => c.key === 'communication')?.score ?? 0;
    const commLvl = comm >= 75 ? 'Cao' : comm >= 50 ? 'Khá' : 'Cần cải thiện';
    const good = s.perAnswer.filter((p) => p.score >= 65).length;
    return [
      { value: tech != null ? `${tech}%` : '—', label: 'Chính xác kỹ thuật', color: '#16a34a' },
      { value: commLvl, label: 'Khả năng giao tiếp', color: '#4f46e5' },
      { value: `${good}/${s.perAnswer.length}`, label: 'Câu đạt tốt', color: '#ea7317' },
    ];
  });

  questions = computed(() =>
    (this.score()?.perAnswer ?? []).map((p, i) => ({
      num: p.index ?? i + 1,
      score: p.score,
      text: this.pairs()[i]?.question || `Câu hỏi ${p.index ?? i + 1}`,
      answer: this.pairs()[i]?.answer || '',
      feedback: p.feedback,
    })),
  );

  reviewTopics = computed(() => {
    const s = this.score();
    if (!s) return [];
    return s.criteria
      .filter((c) => c.score < 75)
      .sort((a, b) => a.score - b.score)
      .slice(0, 3)
      .map((c) => {
        const weak = c.score < 50;
        return {
          name: this.label(c.key),
          gap: `${c.score}%`,
          badge: weak
            ? 'font-size:11px;font-weight:800;color:#e11d69;background:#fdeef2;padding:3px 8px;border-radius:7px;'
            : 'font-size:11px;font-weight:800;color:#c2680c;background:#fff4e5;padding:3px 8px;border-radius:7px;',
        };
      });
  });

  meta = computed(() => {
    const cfg = this.cfg();
    const items: { k: string; v: string }[] = [];
    if (cfg?.role) items.push({ k: 'Vị trí', v: cfg.role });
    if (cfg?.level) items.push({ k: 'Độ khó', v: cfg.level });
    items.push({ k: 'Số câu hỏi', v: `${this.pairs().length} câu` });
    const typeLabel = { mixed: 'Tổng hợp', technical: 'Chuyên môn', behavioral: 'Hành vi' }[cfg?.interviewType ?? 'mixed'] || 'Tổng hợp';
    items.push({ k: 'Định dạng', v: typeLabel });
    if (cfg?.durationMin) items.push({ k: 'Thời lượng', v: `${cfg.durationMin} phút` });
    return items;
  });

  /** Escape ký tự HTML — label có thể rơi về key thô từ backend/AI, không được nhúng thẳng vào SVG. */
  private static escHtml(s: string): string {
    return s.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
  }

  radar = computed<SafeHtml>(() => {
    const s = this.score();
    const axes = (s?.criteria ?? []).map((c) => ({ l: ReportComponent.escHtml(this.label(c.key)), v: c.score }));
    if (axes.length < 3) return this.sanitizer.bypassSecurityTrustHtml('');
    const cx = 150, cy = 140, R = 104, n = axes.length;
    const pt = (i: number, r: number): [number, number] => {
      const a = -Math.PI / 2 + (i * 2 * Math.PI) / n;
      return [cx + r * Math.cos(a), cy + r * Math.sin(a)];
    };
    let rings = '';
    [0.25, 0.5, 0.75, 1].forEach((f) => {
      const p = axes.map((_, i) => pt(i, R * f).map((x) => x.toFixed(1)).join(',')).join(' ');
      rings += `<polygon points="${p}" fill="none" stroke="#eef1f6" stroke-width="1"/>`;
    });
    let spokes = '';
    axes.forEach((_, i) => {
      const [x, y] = pt(i, R);
      spokes += `<line x1="${cx}" y1="${cy}" x2="${x.toFixed(1)}" y2="${y.toFixed(1)}" stroke="#eef1f6" stroke-width="1"/>`;
    });
    const dpts = axes.map((a, i) => pt(i, (R * a.v) / 100).map((x) => x.toFixed(1)).join(',')).join(' ');
    let dots = '';
    axes.forEach((a, i) => {
      const [x, y] = pt(i, (R * a.v) / 100);
      dots += `<circle cx="${x.toFixed(1)}" cy="${y.toFixed(1)}" r="3.5" fill="#4f46e5"/>`;
    });
    let labels = '';
    axes.forEach((a, i) => {
      const [x, y] = pt(i, R + 22);
      const anchor = Math.abs(x - cx) < 8 ? 'middle' : x > cx ? 'start' : 'end';
      labels += `<text x="${x.toFixed(1)}" y="${(y + 4).toFixed(1)}" font-size="11" font-weight="700" fill="#64748b" text-anchor="${anchor}" font-family="Plus Jakarta Sans,sans-serif">${a.l}</text>`;
    });
    return this.sanitizer.bypassSecurityTrustHtml(
      `<svg width="300" height="290" viewBox="0 0 300 290">${rings}${spokes}<polygon points="${dpts}" fill="rgba(79,70,229,.16)" stroke="#4f46e5" stroke-width="2"/>${dots}${labels}</svg>`,
    );
  });

  retry(e?: Event) {
    e?.preventDefault();
    this.state.resetConversation();
    const id = this.jdId();
    this.router.navigate(id ? ['/interview', id] : ['/jds']);
  }
}
