import { Component, DestroyRef, OnInit, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { CommonModule } from '@angular/common';
import { ActivatedRoute, Router, RouterModule } from '@angular/router';
import { DomSanitizer, SafeHtml } from '@angular/platform-browser';
import { InterviewApiService } from '../../core/services/interview-api.service';
import { ToastService } from '../../core/services/toast.service';
import { TopicView as ApiTopic, CvView, MatchResult } from '../../core/models/interview.models';

type Prio = 'Ưu tiên cao' | 'Trung bình' | 'Bổ sung';

interface ConceptRaw {
  id: string;
  title: string;
  why: string;
  core: string;
  done: boolean;
}

interface TopicRaw {
  name: string;
  prio: Prio;
  icon: string;
  c1: string;
  c2: string;
  items: ConceptRaw[];
}

interface CoreEntry {
  core: string[];
  code?: string;
  tags: string[];
}

interface ConceptView {
  title: string;
  why: string;
  ti: number;
  ci: number;
  open: boolean;
  wrapStyle: string;
  boxStyle: string;
  showCheck: boolean;
  titleStyle: string;
  chevBtn: string;
  chevStyle: string;
  core: string[];
  hasCode: boolean;
  code: string;
  tags: string[];
}

interface TopicView {
  name: string;
  icon: SafeHtml;
  iconStyle: string;
  prio: Prio;
  prioStyle: string;
  doneText: string;
  items: ConceptView[];
}

interface SkillView {
  name: string;
  lvl: string;
  lvlStyle: string;
  barStyle: string;
}

@Component({
  selector: 'app-knowledge-summary',
  standalone: true,
  imports: [CommonModule, RouterModule],
  templateUrl: './knowledge-summary.component.html',
})
export class KnowledgeSummaryComponent implements OnInit {
  private sanitizer = inject(DomSanitizer);
  private destroyRef = inject(DestroyRef);
  private api = inject(InterviewApiService);
  private route = inject(ActivatedRoute);
  private router = inject(Router);
  private toast = inject(ToastService);

  jdId = '';
  jdTitle = signal('Tổng hợp kiến thức');
  jdCompany = signal('');
  topics = signal<TopicRaw[]>([]);
  open = signal<string | null>(null);
  loading = signal(true);

  // CV & độ phù hợp
  cv = signal<CvView | null>(null);
  uploadingCv = signal(false);
  matching = signal(false);
  matchResult = signal<MatchResult | null>(null);
  matchedAt = signal<string | null>(null);

  // Kiến thức cốt lõi cho từng khái niệm (nội dung trình bày do frontend cung cấp).

  // palette icon + màu gán theo thứ tự topic (phần trình bày do frontend quyết định)
  private readonly icons: string[] = [
    '<path d="M12 2a10 10 0 1 0 10 10"/><path d="M12 6a6 6 0 1 0 6 6"/><circle cx="12" cy="12" r="1.6" fill="currentColor"/>',
    '<path d="M13 2 3 14h9l-1 8 10-12h-9z"/>',
    '<path d="M4 3h16v18H4z" fill="none"/><path d="M8 12h4M10 12v6M14 12h4v6"/>',
    '<rect x="3" y="3" width="7" height="7" rx="1"/><rect x="14" y="3" width="7" height="7" rx="1"/><rect x="8" y="14" width="7" height="7" rx="1"/><path d="M6.5 10v2M17.5 10v2M6.5 12h11"/>',
    '<path d="M9 2v6l-5 9a2 2 0 0 0 1.8 3h12.4A2 2 0 0 0 20 17l-5-9V2"/><path d="M8 2h8"/>',
    '<circle cx="12" cy="12" r="10"/><path d="M12 2a10 10 0 0 0 0 20"/>',
  ];
  private readonly colors: [string, string][] = [
    ['#eef0ff', '#4f46e5'], ['#fdf0e7', '#ea7317'], ['#eaf1ff', '#2f6bff'],
    ['#eafaf1', '#16a34a'], ['#fdeef2', '#e11d69'], ['#f1eefe', '#7c3aed'],
  ];

  ngOnInit() {
    this.jdId = this.route.snapshot.paramMap.get('id') || '';
    if (!this.jdId) { this.router.navigate(['/jds']); return; }

    // Header + kết quả match đã lưu (nếu có)
    this.api.jd(this.jdId).pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: (jd) => {
        this.jdTitle.set(jd.title || jd.role || 'Tổng hợp kiến thức');
        this.jdCompany.set(jd.company || '');
        if (jd.matchFitScore != null) {
          this.matchResult.set({ fitScore: jd.matchFitScore, matched: jd.matchMatched || [], missing: jd.matchMissing || [], suggestion: jd.matchSuggestion || '' });
          this.matchedAt.set(jd.matchedAt);
        }
      },
      error: () => {},
    });

    // CV hiện tại của user
    this.api.cv().pipe(takeUntilDestroyed(this.destroyRef)).subscribe({ next: (v) => this.cv.set(v), error: () => this.cv.set(null) });

    // Kiến thức GẮN THEO JD này
    this.api.knowledge(this.jdId).pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: (list) => { this.topics.set(list.map((t, i) => this.mapTopic(t, i))); this.loading.set(false); },
      error: () => { this.topics.set([]); this.loading.set(false); },
    });
  }

  onCvFile(e: Event) {
    const input = e.target as HTMLInputElement;
    const file = input.files?.[0];
    input.value = '';
    if (!file || this.uploadingCv()) return;
    this.uploadingCv.set(true);
    this.api.uploadCv(file).pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: (v) => { this.cv.set(v); this.uploadingCv.set(false); this.toast.success('Đã tải & phân tích CV.'); },
      error: (err) => { this.uploadingCv.set(false); this.toast.error('Lỗi đọc CV: ' + (err?.error?.error || 'thử lại')); },
    });
  }

  runMatch() {
    if (this.matching()) return;
    if (!this.cv()) { this.toast.warning('Hãy upload CV trước khi kiểm tra độ phù hợp.'); return; }
    this.matching.set(true);
    this.api.match(this.jdId).pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: (r) => { this.matchResult.set(r); this.matchedAt.set(null); this.matching.set(false); },
      error: (err) => { this.matching.set(false); this.toast.error('Lỗi kiểm tra: ' + (err?.error?.error || 'thử lại')); },
    });
  }

  fitColor(v: number) { return v >= 75 ? '#16a34a' : v >= 50 ? '#ea7317' : '#e11d69'; }

  private mapTopic(t: ApiTopic, i: number): TopicRaw {
    const [c1, c2] = this.colors[i % this.colors.length];
    const prio: Prio =
      t.priority === 'Ưu tiên cao' || t.priority === 'Bổ sung' ? t.priority : 'Trung bình';
    return {
      name: t.name,
      prio,
      c1,
      c2,
      icon: this.icons[i % this.icons.length],
      items: (t.items || []).map((c) => ({ id: c.id, title: c.title, why: c.why, core: c.core, done: c.done })),
    };
  }

  /** Tách chuỗi "kiến thức cốt lõi" từ backend thành các gạch đầu dòng. */
  private coreBullets(core: string | undefined, why: string): string[] {
    const t = (core || '').trim();
    if (!t) return [why];
    const parts = t
      .split(/\r?\n|(?:^|\s)[-•]\s+|;\s+/)
      .map((s) => s.replace(/^[-•]\s*/, '').trim())
      .filter(Boolean);
    return parts.length ? parts : [t];
  }

  private readonly prioMap: Record<Prio, [string, string]> = {
    'Ưu tiên cao': ['#fdeef2', '#e11d69'],
    'Trung bình': ['#fff4e5', '#c2680c'],
    'Bổ sung': ['#f1f4f9', '#64748b'],
  };

  topicsView = computed<TopicView[]>(() =>
    this.topics().map((t, ti) => {
      const d = t.items.filter((x) => x.done).length;
      const [pbg, pfg] = this.prioMap[t.prio];
      return {
        name: t.name,
        icon: this.sanitizer.bypassSecurityTrustHtml(
          `<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">${t.icon}</svg>`,
        ),
        iconStyle: `width:42px;height:42px;border-radius:12px;background:${t.c1};color:${t.c2};display:flex;align-items:center;justify-content:center;flex:0 0 42px;`,
        prio: t.prio,
        prioStyle: `font-size:11px;font-weight:700;padding:4px 11px;border-radius:20px;background:${pbg};color:${pfg};white-space:nowrap;`,
        doneText: `${d}/${t.items.length} khái niệm đã ôn`,
        items: t.items.map((c, ci) => {
          const isOpen = this.open() === `${ti}-${ci}`;
          const cm = { core: this.coreBullets(c.core, c.why), code: '', tags: [] as string[] };
          return {
            title: c.title,
            why: c.why,
            ti,
            ci,
            open: isOpen,
            wrapStyle: `border-radius:14px;transition:background .12s;background:${isOpen ? '#f7f8ff' : c.done ? '#f8faf8' : 'transparent'};border:1px solid ${isOpen ? '#e6e9fb' : 'transparent'};`,
            boxStyle: `width:22px;height:22px;border-radius:7px;flex:0 0 22px;margin-top:1px;display:flex;align-items:center;justify-content:center;cursor:pointer;border:2px solid ${c.done ? '#16a34a' : '#d5dbe6'};background:${c.done ? '#16a34a' : '#fff'};`,
            showCheck: c.done,
            titleStyle: `font-size:13.5px;font-weight:700;color:${c.done ? '#94a3b8' : '#0f172a'};text-decoration:${c.done ? 'line-through' : 'none'};`,
            chevBtn: `display:flex;align-items:center;justify-content:center;width:32px;height:32px;border-radius:9px;border:1px solid ${isOpen ? '#d3d8f7' : '#eef0fb'};background:${isOpen ? '#eef0ff' : '#fff'};cursor:pointer;flex:0 0 32px;margin-top:1px;transition:all .15s;`,
            chevStyle: `display:flex;transition:transform .2s;transform:rotate(${isOpen ? 180 : 0}deg);`,
            // Nội dung do AI sinh (từ JD user nhập) -> KHÔNG bypass sanitizer, render text thuần (chống XSS).
            core: cm.core,
            hasCode: !!cm.code,
            code: cm.code ?? '',
            tags: cm.tags,
          };
        }),
      };
    }),
  );

  toggleOpen(ti: number, ci: number) {
    const key = `${ti}-${ci}`;
    this.open.set(this.open() === key ? null : key);
  }

  total = computed(() => this.topics().reduce((n, t) => n + t.items.length, 0));
  doneCount = computed(() => this.topics().reduce((n, t) => n + t.items.filter((x) => x.done).length, 0));
  pct = computed(() => (this.total() ? Math.round((this.doneCount() / this.total()) * 100) : 0));


  toggle(ti: number, ci: number) {
    const concept = this.topics()[ti]?.items[ci];
    if (!concept) return;
    // optimistic update
    this.topics.update((topics) =>
      topics.map((tp, i) =>
        i !== ti ? tp : { ...tp, items: tp.items.map((it, j) => (j !== ci ? it : { ...it, done: !it.done })) },
      ),
    );
    this.api.toggleConcept(concept.id).pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      error: () => {
        // revert nếu lỗi
        this.topics.update((topics) =>
          topics.map((tp, i) =>
            i !== ti ? tp : { ...tp, items: tp.items.map((it, j) => (j !== ci ? it : { ...it, done: !it.done })) },
          ),
        );
      },
    });
  }
}
