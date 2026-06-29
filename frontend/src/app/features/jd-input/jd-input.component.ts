import { Component, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { NzFormModule } from 'ng-zorro-antd/form';
import { NzInputModule } from 'ng-zorro-antd/input';
import { NzSelectModule } from 'ng-zorro-antd/select';
import { NzButtonModule } from 'ng-zorro-antd/button';
import { NzSliderModule } from 'ng-zorro-antd/slider';
import { NzCollapseModule } from 'ng-zorro-antd/collapse';
import { NzCheckboxModule } from 'ng-zorro-antd/checkbox';
import { NzTagModule } from 'ng-zorro-antd/tag';
import { NzAlertModule } from 'ng-zorro-antd/alert';
import { NzMessageService } from 'ng-zorro-antd/message';
import { NzSpinModule } from 'ng-zorro-antd/spin';

import { InterviewApiService } from '../../core/services/interview-api.service';
import { SessionStateService } from '../../core/services/session-state.service';
import { SpeechService } from '../../core/services/speech.service';
import { InterviewType, StudyPlan } from '../../core/models/interview.models';

@Component({
  selector: 'app-jd-input',
  standalone: true,
  imports: [
    CommonModule, FormsModule, NzFormModule, NzInputModule, NzSelectModule, NzButtonModule,
    NzSliderModule, NzCollapseModule, NzCheckboxModule, NzTagModule, NzAlertModule, NzSpinModule,
  ],
  template: `
    <div class="grid lg:grid-cols-5 gap-5">
      <!-- form -->
      <div class="lg:col-span-3 bg-white dark:bg-slate-900 rounded-2xl border border-slate-200 dark:border-slate-800 p-5 shadow-sm">
        <h2 class="font-bold text-lg mb-1">Mô tả công việc (JD)</h2>
        <p class="text-sm text-slate-400 mb-4">Dán JD vào đây — AI phân tích & tạo danh sách kiến thức cần ôn trước phỏng vấn.</p>

        <div class="grid sm:grid-cols-3 gap-3 mb-3">
          <div>
            <label class="text-xs font-medium text-slate-500">Vị trí / Role</label>
            <input nz-input [(ngModel)]="role" placeholder="VD: Frontend Developer" class="mt-1" />
          </div>
          <div>
            <label class="text-xs font-medium text-slate-500">Cấp độ</label>
            <nz-select [(ngModel)]="level" class="mt-1 w-full">
              <nz-option *ngFor="let l of levels" [nzValue]="l" [nzLabel]="l"></nz-option>
            </nz-select>
          </div>
          <div>
            <label class="text-xs font-medium text-slate-500">Loại phỏng vấn</label>
            <nz-select [(ngModel)]="itype" class="mt-1 w-full">
              <nz-option nzValue="mixed" nzLabel="Tổng hợp"></nz-option>
              <nz-option nzValue="technical" nzLabel="Chuyên môn"></nz-option>
              <nz-option nzValue="behavioral" nzLabel="Hành vi"></nz-option>
            </nz-select>
          </div>
        </div>

        <textarea nz-input [(ngModel)]="jd" rows="11"
          placeholder="Dán nội dung JD vào đây..."></textarea>

        <div class="flex items-center gap-4 mt-4 flex-wrap">
          <div class="flex-1 min-w-[220px]">
            <label class="text-xs font-medium text-slate-500">Thời lượng: <span class="text-indigo-500 font-semibold">{{ duration }}</span> phút</label>
            <nz-slider [(ngModel)]="duration" [nzMin]="15" [nzMax]="30" [nzStep]="5"></nz-slider>
          </div>
          <button nz-button nzType="primary" nzSize="large" [nzLoading]="loading()" (click)="analyze()">
            Phân tích JD
          </button>
        </div>
      </div>

      <!-- info -->
      <div class="lg:col-span-2 space-y-4">
        <nz-alert *ngIf="!speech.sttSupported" nzType="warning" nzShowIcon
          nzMessage="Nhận diện giọng nói hoạt động tốt nhất trên Chrome/Edge"
          nzDescription="Trình duyệt hiện tại có thể không hỗ trợ — bạn vẫn có thể gõ câu trả lời trong phòng phỏng vấn."></nz-alert>

        <div class="bg-gradient-to-br from-indigo-50 to-violet-50 dark:from-indigo-950/40 dark:to-violet-950/40 rounded-2xl border border-indigo-100 dark:border-indigo-900 p-4 text-xs text-slate-500 dark:text-slate-400 leading-relaxed">
          <b class="text-slate-700 dark:text-slate-200">Quy trình:</b> Nhập JD → AI tạo study notes → vào phòng phỏng vấn voice-to-voice (AI hỏi, bạn trả lời, AI đào sâu theo câu trả lời) → kết thúc → AI chấm điểm theo 4 tiêu chí có trọng số.
          <div class="mt-2">Gemini key cấu hình ở backend (biến môi trường <code>GEMINI_API_KEY</code>).</div>
        </div>
      </div>
    </div>

    <!-- study notes -->
    <div *ngIf="study() as s" class="mt-6 fade-in">
      <div class="bg-white dark:bg-slate-900 rounded-2xl border border-slate-200 dark:border-slate-800 p-5 shadow-sm">
        <div class="flex items-center justify-between mb-4 flex-wrap gap-3">
          <div>
            <h2 class="font-bold text-lg">📚 Kiến thức cần ôn trước phỏng vấn</h2>
            <p class="text-sm text-slate-400 mt-1">{{ s.summary }}</p>
          </div>
          <button nz-button nzType="primary" nzSize="large" (click)="startInterview()"
            class="!bg-emerald-500 !border-emerald-500">Bắt đầu phỏng vấn →</button>
        </div>

        <div class="grid md:grid-cols-2 gap-4">
          <div>
            <h3 class="font-semibold text-sm mb-2 text-slate-500">Chủ đề trọng tâm</h3>
            <nz-collapse>
              <nz-collapse-panel *ngFor="let t of s.topics" [nzHeader]="t.name">
                <p class="italic text-slate-500 mb-2">{{ t.why }}</p>
                <ul class="list-disc pl-5 space-y-1 text-sm">
                  <li *ngFor="let p of t.points">{{ p }}</li>
                </ul>
              </nz-collapse-panel>
            </nz-collapse>
          </div>
          <div class="space-y-4">
            <div>
              <h3 class="font-semibold text-sm mb-2 text-slate-500">Câu hỏi thường gặp</h3>
              <div class="flex flex-wrap gap-1.5">
                <nz-tag *ngFor="let q of s.commonQuestions" nzColor="geekblue">{{ q }}</nz-tag>
              </div>
            </div>
            <div>
              <h3 class="font-semibold text-sm mb-2 text-slate-500">Tài nguyên ôn tập</h3>
              <a *ngFor="let r of s.resources" [href]="r.url" target="_blank"
                class="block text-sm text-indigo-500 hover:underline">🔗 {{ r.title }}</a>
            </div>
          </div>
        </div>
      </div>
    </div>
  `,
})
export class JdInputComponent {
  private api = inject(InterviewApiService);
  private state = inject(SessionStateService);
  private router = inject(Router);
  private msg = inject(NzMessageService);
  speech = inject(SpeechService);

  levels = ['Intern', 'Fresher', 'Junior', 'Middle', 'Senior', 'Lead'];

  jd = '';
  role = '';
  level = 'Junior';
  itype: InterviewType = 'mixed';
  duration = 20;

  loading = signal(false);
  study = signal<StudyPlan | null>(this.state.study());

  analyze() {
    if (!this.jd.trim()) { this.msg.warning('Hãy dán nội dung JD trước.'); return; }
    this.loading.set(true);
    const cfg = {
      jd: this.jd.trim(), role: this.role.trim() || '(không rõ)',
      level: this.level, interviewType: this.itype, durationMin: this.duration,
    };
    this.state.setConfig(cfg);
    this.api.analyze(cfg).subscribe({
      next: (s) => { this.study.set(s); this.state.setStudy(s); this.loading.set(false); },
      error: (e) => { this.msg.error('Lỗi phân tích: ' + errMsg(e)); this.loading.set(false); },
    });
  }

  startInterview() {
    this.state.resetConversation();
    this.router.navigate(['/interview']);
  }
}

function errMsg(e: any): string {
  return e?.error?.error || e?.error?.message || e?.message || 'Không xác định';
}
