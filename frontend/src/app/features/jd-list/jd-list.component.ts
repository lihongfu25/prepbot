import { Component, DestroyRef, OnInit, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterModule } from '@angular/router';
import { InterviewApiService } from '../../core/services/interview-api.service';
import { JdView as ApiJd } from '../../core/models/interview.models';

type Status = 'ready' | 'interviewed' | 'new';
type Filter = 'all' | 'ready' | 'interviewed' | 'senior';
type Level = 'Junior' | 'Middle' | 'Senior' | 'Lead';

interface JdItem {
  id: string;
  title: string;
  company: string;
  logo: string;
  c1: string;
  c2: string;
  level: Level;
  skills: string[];
  date: string;
  status: Status;
}

interface JdView extends JdItem {
  logoStyle: string;
  tagStyle: string;
  statusText: string;
  dotStyle: string;
}

@Component({
  selector: 'app-jd-list',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterModule],
  templateUrl: './jd-list.component.html',
})
export class JdListComponent implements OnInit {
  private api = inject(InterviewApiService);
  private destroyRef = inject(DestroyRef);
  private route = inject(ActivatedRoute);
  query = signal('');
  filter = signal<Filter>('all');

  modalOpen = signal(false);
  analyzing = signal(false);
  extracting = signal(false);
  fTitle = signal('');
  fCompany = signal('');
  fLevel = signal<Level>('Senior');
  fBody = signal('');

  /** Upload file JD -> AI đọc & tự điền các trường. */
  onFile(e: Event) {
    const input = e.target as HTMLInputElement;
    const file = input.files?.[0];
    input.value = ''; // cho phép chọn lại cùng file
    if (!file || this.extracting()) return;
    this.extracting.set(true);
    this.api.extractJd(file).pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: (r) => {
        if (r.role) this.fTitle.set(r.role);
        if (r.company) this.fCompany.set(r.company);
        if (r.level) this.fLevel.set(this.normLevel(r.level));
        if (r.body) this.fBody.set(r.body);
        this.extracting.set(false);
      },
      error: () => this.extracting.set(false),
    });
  }

  readonly filterDefs: { key: Filter; label: string }[] = [
    { key: 'all', label: 'Tất cả' },
    { key: 'ready', label: 'Sẵn sàng' },
    { key: 'interviewed', label: 'Đã phỏng vấn' },
    { key: 'senior', label: 'Senior+' },
  ];

  jds = signal<JdItem[]>([]);
  loading = signal(true);

  private readonly palette: [string, string][] = [
    ['#e8f0fe', '#1a73e8'], ['#e6f7f4', '#0f9d8f'], ['#fdeef2', '#e11d69'],
    ['#f1eefe', '#7c3aed'], ['#fff1ea', '#ee4d2d'], ['#eaf1ff', '#2f6bff'],
  ];

  ngOnInit() {
    const q = this.route.snapshot.queryParamMap.get('q');
    if (q) this.query.set(q);   // prefill khi search từ dashboard

    this.api.jds().pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: (list) => { this.jds.set(list.map((v, i) => this.mapJd(v, i))); this.loading.set(false); },
      error: () => { this.jds.set([]); this.loading.set(false); },
    });
  }

  private normLevel(l: string): Level {
    return (['Junior', 'Middle', 'Senior', 'Lead'] as Level[]).includes(l as Level) ? (l as Level) : 'Middle';
  }

  private mapJd(v: ApiJd, i: number): JdItem {
    const [c1, c2] = this.palette[i % this.palette.length];
    const name = v.company || v.title || '?';
    return {
      id: v.id, title: v.title, company: v.company || '', logo: name.charAt(0).toUpperCase(),
      c1, c2, level: this.normLevel(v.level), skills: v.skills || [],
      date: v.date, status: (v.status as Status) || 'new',
    };
  }

  private readonly levelTag: Record<Level, [string, string]> = {
    Junior: ['#eafaf1', '#16a34a'],
    Middle: ['#fff4e5', '#c2680c'],
    Senior: ['#eef0ff', '#4f46e5'],
    Lead: ['#fdeef2', '#e11d69'],
  };

  private readonly statusMap: Record<Status, [string, string]> = {
    ready: ['#4f46e5', 'Sẵn sàng phỏng vấn'],
    interviewed: ['#16a34a', 'Đã phỏng vấn'],
    new: ['#94a3b8', 'Chưa ôn tập'],
  };

  visibleJds = computed<JdView[]>(() => {
    const q = this.query().trim().toLowerCase();
    const f = this.filter();
    return this.jds()
      .filter((j) => {
        const okQ = !q || (j.title + ' ' + j.company).toLowerCase().includes(q);
        const okF =
          f === 'all' ||
          (f === 'ready' && j.status !== 'interviewed') ||
          (f === 'interviewed' && j.status === 'interviewed') ||
          (f === 'senior' && (j.level === 'Senior' || j.level === 'Lead'));
        return okQ && okF;
      })
      .map((j) => {
        const [dot, statusText] = this.statusMap[j.status];
        const [bg, fg] = this.levelTag[j.level];
        return {
          ...j,
          logoStyle: `width:48px;height:48px;border-radius:13px;background:${j.c1};color:${j.c2};display:flex;align-items:center;justify-content:center;font-weight:800;font-size:17px;flex:0 0 48px;`,
          tagStyle: `font-size:11px;font-weight:700;padding:4px 11px;border-radius:20px;background:${bg};color:${fg};white-space:nowrap;`,
          statusText,
          dotStyle: `width:6px;height:6px;border-radius:50%;background:${dot};margin-left:2px;`,
        };
      });
  });

  openModal() {
    this.modalOpen.set(true);
  }

  closeModal() {
    this.modalOpen.set(false);
    this.analyzing.set(false);
  }

  submitJd() {
    if (this.analyzing()) return;
    const body = this.fBody().trim();
    if (!body) return;
    this.analyzing.set(true);
    this.api
      .createJd({ body, title: this.fTitle().trim(), company: this.fCompany().trim(), level: this.fLevel() })
      .pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
        next: (v) => {
          this.jds.update((list) => [this.mapJd(v, 0), ...list]);
          this.modalOpen.set(false);
          this.analyzing.set(false);
          this.fTitle.set('');
          this.fCompany.set('');
          this.fBody.set('');
        },
        error: () => this.analyzing.set(false),
      });
  }
}
