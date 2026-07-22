import { Component, DestroyRef, OnInit, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { CommonModule } from '@angular/common';
import { RouterModule } from '@angular/router';
import { InterviewApiService } from '../../core/services/interview-api.service';

type Status = 'done' | 'pending';
type Tab = 'all' | 'done' | 'pending';

interface Session {
  id: string;
  jdId: string | null;
  title: string;
  company: string;
  logo: string;
  c1: string;
  c2: string;
  date: string;
  duration: string;
  questions: string;
  score: number | null;
  status: Status;
}

interface RowView extends Session {
  logoStyle: string;
  scoreText: string;
  scoreStyle: string;
  done: boolean;
  pending: boolean;
}

@Component({
  selector: 'app-interviews',
  standalone: true,
  imports: [CommonModule, RouterModule],
  templateUrl: './interviews.component.html',
})
export class InterviewsComponent implements OnInit {
  private api = inject(InterviewApiService);
  private destroyRef = inject(DestroyRef);
  tab = signal<Tab>('all');

  private all = signal<Session[]>([]);
  loading = signal(true);

  private readonly palette: [string, string][] = [
    ['#e8f0fe', '#1a73e8'], ['#e6f7f4', '#0f9d8f'], ['#fff1ea', '#ee4d2d'],
    ['#f1eefe', '#7c3aed'], ['#fdeef2', '#e11d69'], ['#eaf1ff', '#2f6bff'],
  ];

  ngOnInit() {
    this.api.interviews().pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: (list) => {
        this.all.set(
          list.map((r, i) => {
            const [c1, c2] = this.palette[i % this.palette.length];
            const name = r.company || r.title || '?';
            return {
              id: r.id, jdId: r.jdId, title: r.title, company: r.company || '', logo: name.charAt(0).toUpperCase(),
              c1, c2, date: r.date, duration: r.duration, questions: r.questions,
              score: r.score, status: (r.status === 'done' ? 'done' : 'pending') as Status,
            };
          }),
        );
        this.loading.set(false);
      },
      error: () => { this.all.set([]); this.loading.set(false); },
    });
  }

  private doneList = computed(() => this.all().filter((r) => r.status === 'done'));

  private scoreStyle(v: number | null): string {
    if (v == null) return 'font-size:13px;font-weight:700;color:#cbd3e1;';
    const c = v >= 8 ? '#16a34a' : v >= 6.5 ? '#ea7317' : '#e11d69';
    const bg = v >= 8 ? '#eafaf1' : v >= 6.5 ? '#fdf0e7' : '#fdeef2';
    return `display:inline-flex;align-items:center;justify-content:center;min-width:46px;height:30px;padding:0 10px;border-radius:9px;font-weight:800;font-size:14px;background:${bg};color:${c};`;
  }

  rows = computed<RowView[]>(() => {
    const t = this.tab();
    return this.all()
      .filter((r) => t === 'all' || r.status === t)
      .map((r) => ({
        ...r,
        logoStyle: `width:44px;height:44px;border-radius:12px;background:${r.c1};color:${r.c2};display:flex;align-items:center;justify-content:center;font-weight:800;font-size:16px;flex:0 0 44px;`,
        scoreText: r.score == null ? '—' : r.score.toFixed(1),
        scoreStyle: this.scoreStyle(r.score),
        done: r.status === 'done',
        pending: r.status === 'pending',
      }));
  });

  stats = computed(() => {
    const done = this.doneList();
    const avg = done.length ? (done.reduce((a, b) => a + (b.score ?? 0), 0) / done.length).toFixed(1) : '0.0';
    const best = done.length ? Math.max(...done.map((r) => r.score ?? 0)).toFixed(1) : '0.0';
    return [
      { label: 'Tổng buổi phỏng vấn', value: this.all().length, unit: 'buổi', color: '#0f172a' },
      { label: 'Đã hoàn thành', value: done.length, unit: 'buổi', color: '#16a34a' },
      { label: 'Điểm cao nhất', value: best, unit: '/10', color: '#4f46e5' },
      { label: 'Điểm trung bình', value: avg, unit: '/10', color: '#ea7317' },
    ];
  });

  readonly tabDefs: { key: Tab; label: string; count: () => number }[] = [
    { key: 'all', label: 'Tất cả', count: () => this.all().length },
    { key: 'done', label: 'Hoàn thành', count: () => this.doneList().length },
    { key: 'pending', label: 'Đang chờ', count: () => this.all().length - this.doneList().length },
  ];
}
