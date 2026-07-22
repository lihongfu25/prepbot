import { Component, DestroyRef, OnInit, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router, RouterModule } from '@angular/router';
import { DomSanitizer, SafeHtml } from '@angular/platform-browser';
import { InterviewApiService } from '../../core/services/interview-api.service';
import { AuthService } from '../../core/services/auth.service';

interface Stat {
  icon: SafeHtml;
  iconWrap: string;
  value: string;
  label: string;
  delta: string;
  deltaClass: string;
}

interface Jd {
  id: string;
  logo: string;
  logoStyle: string;
  title: string;
  meta: string;
  level: string;
  tagStyle: string;
}

interface RecentInterview {
  score: string;
  scoreStyle: string;
  title: string;
  date: string;
  status: string;
  statusStyle: string;
  link: string;
}

@Component({
  selector: 'app-dashboard',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterModule],
  templateUrl: './dashboard.component.html',
})
export class DashboardComponent implements OnInit {
  private api = inject(InterviewApiService);
  private destroyRef = inject(DestroyRef);
  private auth = inject(AuthService);
  private router = inject(Router);
  constructor(private sanitizer: DomSanitizer) {}

  // Search ở header: lọc nhanh JD & buổi phỏng vấn gần đây; Enter -> sang /jds.
  search = signal('');
  filteredJds = computed(() => {
    const q = this.search().trim().toLowerCase();
    return q ? this.jds().filter((j) => (j.title + ' ' + j.meta).toLowerCase().includes(q)) : this.jds();
  });
  filteredInterviews = computed(() => {
    const q = this.search().trim().toLowerCase();
    return q ? this.interviews().filter((v) => v.title.toLowerCase().includes(q)) : this.interviews();
  });
  submitSearch() {
    const q = this.search().trim();
    this.router.navigate(['/jds'], q ? { queryParams: { q } } : {});
  }

  // Lời chào & tổng quan (động từ user + DB)
  userName = computed(() => this.auth.user()?.name || 'bạn');
  readonly today = new Intl.DateTimeFormat('vi-VN', { weekday: 'long', day: '2-digit', month: '2-digit', year: 'numeric' })
    .format(new Date())
    .replace(/^\w/, (c) => c.toUpperCase());
  topicsToReview = signal(0);
  pendingCount = signal(0);
  readiness = signal(0);   // /100, suy ra từ điểm trung bình

  private ic(inner: string): SafeHtml {
    return this.sanitizer.bypassSecurityTrustHtml(
      `<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">${inner}</svg>`,
    );
  }

  private iconWrap(bg: string, c: string): string {
    return `width:42px;height:42px;border-radius:12px;background:${bg};color:${c};display:flex;align-items:center;justify-content:center;`;
  }

  private logo(bg: string, c: string): string {
    return `width:42px;height:42px;border-radius:12px;background:${bg};color:${c};display:flex;align-items:center;justify-content:center;font-weight:800;font-size:14px;flex:0 0 42px;`;
  }

  private tag(bg: string, c: string): string {
    return `font-size:11px;font-weight:700;padding:4px 10px;border-radius:20px;background:${bg};color:${c};white-space:nowrap;`;
  }

  private scoreStyle(v: number): string {
    const c = v >= 8 ? '#16a34a' : v >= 6.5 ? '#ea7317' : '#e11d69';
    const bg = v >= 8 ? '#eafaf1' : v >= 6.5 ? '#fdf0e7' : '#fdeef2';
    return `width:44px;height:44px;border-radius:12px;background:${bg};color:${c};display:flex;align-items:center;justify-content:center;font-weight:800;font-size:15px;flex:0 0 44px;`;
  }

  private readonly deltaUp = 'text-[12px] font-bold text-[#16a34a] bg-[#e9f9ef] px-[9px] py-[3px] rounded-[20px]';
  private readonly deltaFlat = 'text-[12px] font-bold text-[#64748b] bg-[#f1f4f9] px-[9px] py-[3px] rounded-[20px]';
  private readonly done = 'text-[11px] font-bold px-[10px] py-1 rounded-[20px] bg-[#eafaf1] text-[#16a34a]';
  private readonly pending = 'text-[11px] font-bold px-[10px] py-1 rounded-[20px] bg-[#fff4e5] text-[#c2680c]';

  stats = signal<Stat[]>([]);
  jds = signal<Jd[]>([]);
  interviews = signal<RecentInterview[]>([]);
  loading = signal(true);

  private readonly palette: [string, string][] = [
    ['#e8f0fe', '#1a73e8'], ['#e6f7f4', '#0f9d8f'], ['#fdeef2', '#e11d69'],
    ['#f1eefe', '#7c3aed'], ['#fff1ea', '#ee4d2d'], ['#eaf1ff', '#2f6bff'],
  ];

  ngOnInit() {
    this.api.dashboard().pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: (d) => {
        this.stats.set([
          { icon: this.ic('<path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8Z"/><path d="M14 2v6h6"/>'), iconWrap: this.iconWrap('#eef0ff', '#4f46e5'), value: String(d.jdCount), label: 'JD đã lưu', delta: '', deltaClass: this.deltaFlat },
          { icon: this.ic('<path d="m22 8-6 4 6 4V8Z"/><rect x="2" y="6" width="14" height="12" rx="2"/>'), iconWrap: this.iconWrap('#fdf0e7', '#ea7317'), value: String(d.interviewCount), label: 'Buổi phỏng vấn', delta: '', deltaClass: this.deltaFlat },
          { icon: this.ic('<path d="M12 2v4"/><path d="m16.2 7.8 2.9-2.9"/><path d="M18 12h4"/><circle cx="12" cy="12" r="4"/>'), iconWrap: this.iconWrap('#eafaf1', '#16a34a'), value: d.avgScore, label: 'Điểm trung bình', delta: '', deltaClass: this.deltaFlat },
          { icon: this.ic('<path d="M12 7v14"/><path d="M3 18a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1h5a4 4 0 0 1 4 4 4 4 0 0 1 4-4h5a1 1 0 0 1 1 1v13a1 1 0 0 1-1 1h-6a3 3 0 0 0-3 3 3 3 0 0 0-3-3z"/>'), iconWrap: this.iconWrap('#fdeef2', '#e11d69'), value: String(d.topicsToReview), label: 'Chủ đề cần ôn', delta: '', deltaClass: this.deltaFlat },
        ]);

        this.jds.set((d.recentJds || []).map((j, i) => {
          const [c1, c2] = this.palette[i % this.palette.length];
          const meta = (j.company || '') + (j.skills?.length ? ' • ' + j.skills.slice(0, 2).join(', ') : '');
          return { id: j.id, logo: (j.company || j.title || '?').charAt(0).toUpperCase(), logoStyle: this.logo(c1, c2), title: j.title, meta, level: j.level, tagStyle: this.tag('#eef0ff', '#4f46e5') };
        }));

        this.interviews.set((d.recentInterviews || []).map((r) => {
          const done = r.status === 'done';
          return { score: r.score == null ? '—' : r.score.toFixed(1), scoreStyle: this.scoreStyle(r.score ?? 0), title: r.title, date: r.date + (r.duration && r.duration !== '—' ? ' • ' + r.duration : ''), status: done ? 'Hoàn thành' : 'Đang chờ', statusStyle: done ? this.done : this.pending, link: done ? `/report/${r.id}` : (r.jdId ? `/interview/${r.jdId}` : '/jds') };
        }));

        this.topicsToReview.set(d.topicsToReview);
        this.pendingCount.set((d.recentInterviews || []).filter((r) => r.status !== 'done').length);
        this.readiness.set(Math.round((parseFloat(d.avgScore) || 0) * 10));
        this.loading.set(false);
      },
      error: () => this.loading.set(false),
    });
  }
}
