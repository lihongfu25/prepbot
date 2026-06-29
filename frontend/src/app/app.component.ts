import { Component, computed, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterOutlet, Router, NavigationEnd } from '@angular/router';
import { NzStepsModule } from 'ng-zorro-antd/steps';
import { SessionStateService } from './core/services/session-state.service';
import { filter, map, startWith } from 'rxjs';
import { toSignal } from '@angular/core/rxjs-interop';

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [CommonModule, RouterOutlet, NzStepsModule],
  template: `
    <header class="sticky top-0 z-30 bg-white/80 dark:bg-slate-900/80 backdrop-blur border-b border-slate-200 dark:border-slate-800">
      <div class="max-w-6xl mx-auto px-4 py-3 flex items-center justify-between">
        <div class="flex items-center gap-2.5">
          <div class="w-9 h-9 rounded-xl bg-gradient-to-br from-indigo-500 to-violet-600 flex items-center justify-center text-white text-lg shadow-lg shadow-indigo-500/30">🎙️</div>
          <div>
            <div class="font-bold text-[15px] leading-tight text-slate-800 dark:text-slate-100">JD → Interview AI</div>
            <div class="text-[11px] text-slate-400">Luyện phỏng vấn voice-to-voice · Angular + Spring Boot + Gemini</div>
          </div>
        </div>
        <button (click)="toggleDark()" class="w-9 h-9 rounded-lg border border-slate-200 dark:border-slate-700 hover:bg-slate-100 dark:hover:bg-slate-800 text-sm">
          {{ dark() ? '☀️' : '🌙' }}
        </button>
      </div>
      <div class="max-w-6xl mx-auto px-4 pb-3">
        <nz-steps [nzCurrent]="step()" nzSize="small">
          <nz-step nzTitle="Nhập JD & Study notes"></nz-step>
          <nz-step nzTitle="Phòng phỏng vấn"></nz-step>
          <nz-step nzTitle="Chấm điểm & Báo cáo"></nz-step>
        </nz-steps>
      </div>
    </header>

    <main class="max-w-6xl mx-auto px-4 py-6 text-slate-800 dark:text-slate-100">
      <router-outlet></router-outlet>
    </main>

    <footer class="max-w-6xl mx-auto px-4 py-8 text-center text-xs text-slate-400">
      JD → Interview AI · Gemini + Fish Audio + Web Speech API · Dữ liệu lưu trên Supabase
    </footer>
  `,
})
export class AppComponent {
  private router = inject(Router);
  state = inject(SessionStateService);
  dark = this.state.dark;

  private url = toSignal(
    this.router.events.pipe(
      filter((e) => e instanceof NavigationEnd),
      map((e) => (e as NavigationEnd).urlAfterRedirects),
      startWith(this.router.url),
    ),
    { initialValue: '/jd' },
  );

  step = computed(() => {
    const u = this.url();
    if (u.startsWith('/interview')) return 1;
    if (u.startsWith('/report')) return 2;
    return 0;
  });

  toggleDark() {
    this.state.toggleDark();
  }
}
