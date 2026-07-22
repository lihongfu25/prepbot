import { Component, computed, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { Router, RouterModule, NavigationEnd } from '@angular/router';
import { DomSanitizer, SafeHtml } from '@angular/platform-browser';
import { toSignal } from '@angular/core/rxjs-interop';
import { filter, map, startWith } from 'rxjs';
import { AuthService } from '../../core/services/auth.service';
import { InterviewApiService } from '../../core/services/interview-api.service';

type NavKey = 'dashboard' | 'jd' | 'interviews';

interface NavItem {
  key: NavKey;
  label: string;
  link: string;
  badge?: string;
  icon: SafeHtml;
}

@Component({
  selector: 'app-sidebar',
  standalone: true,
  imports: [CommonModule, RouterModule],
  templateUrl: './sidebar.component.html',
})
export class SidebarComponent {
  private sanitizer = inject(DomSanitizer);
  private router = inject(Router);
  private auth = inject(AuthService);
  private api = inject(InterviewApiService);

  private counts = signal<{ jd: number; interviews: number }>({ jd: 0, interviews: 0 });

  constructor() {
    this.api.dashboard().subscribe({
      next: (d) => this.counts.set({ jd: d.jdCount, interviews: d.interviewCount }),
      error: () => {},
    });
  }

  /** Badge số cho mục nav, lấy từ dashboard (DB). */
  badgeFor(key: NavKey): string {
    const c = this.counts();
    const n = key === 'jd' ? c.jd : key === 'interviews' ? c.interviews : 0;
    return n > 0 ? String(n) : '';
  }

  private url = toSignal(
    this.router.events.pipe(
      filter((e) => e instanceof NavigationEnd),
      map((e) => (e as NavigationEnd).urlAfterRedirects),
      startWith(this.router.url),
    ),
    { initialValue: this.router.url },
  );

  /** Xác định mục đang active theo URL hiện tại. */
  active = computed<NavKey>(() => {
    const u = this.url();
    if (u.startsWith('/jds') || u.startsWith('/jd') || u.startsWith('/knowledge')) return 'jd';
    if (u.startsWith('/interviews') || u.startsWith('/interview') || u.startsWith('/report')) return 'interviews';
    return 'dashboard';
  });

  user = this.auth.user;
  initials = this.auth.initials;

  logout() {
    this.auth.logout();
    this.router.navigate(['/login']);
  }

  private svg(inner: string): SafeHtml {
    return this.sanitizer.bypassSecurityTrustHtml(
      `<svg width="19" height="19" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">${inner}</svg>`,
    );
  }

  readonly items: NavItem[] = [
    {
      key: 'dashboard', label: 'Tổng quan', link: '/dashboard',
      icon: this.svg('<rect x="3" y="3" width="7" height="9" rx="1.5"/><rect x="14" y="3" width="7" height="5" rx="1.5"/><rect x="14" y="12" width="7" height="9" rx="1.5"/><rect x="3" y="16" width="7" height="5" rx="1.5"/>'),
    },
    {
      key: 'jd', label: 'Danh sách JD', link: '/jds',
      icon: this.svg('<path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8Z"/><path d="M14 2v6h6"/><path d="M8 13h8"/><path d="M8 17h5"/>'),
    },
    {
      key: 'interviews', label: 'Phỏng vấn', link: '/interviews',
      icon: this.svg('<path d="m22 8-6 4 6 4V8Z"/><rect x="2" y="6" width="14" height="12" rx="2"/>'),
    },
  ];
}
