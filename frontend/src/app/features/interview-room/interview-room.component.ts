import { Component, DestroyRef, OnDestroy, OnInit, inject, signal, computed } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { CommonModule, Location } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterModule } from '@angular/router';
import { ToastService } from '../../core/services/toast.service';

import { InterviewApiService } from '../../core/services/interview-api.service';
import { SessionStateService } from '../../core/services/session-state.service';
import { SpeechService } from '../../core/services/speech.service';
import { AuthService } from '../../core/services/auth.service';
import { Turn } from '../../core/models/interview.models';

type Phase = 'preparing' | 'ai-speaking' | 'awaiting' | 'recording' | 'transcribing' | 'scoring';

@Component({
	selector: 'app-interview-room',
	standalone: true,
	imports: [CommonModule, FormsModule, RouterModule],
	templateUrl: './interview-room.component.html',
})
export class InterviewRoomComponent implements OnInit, OnDestroy {
	private api = inject(InterviewApiService);
	private state = inject(SessionStateService);
	private router = inject(Router);
	private location = inject(Location);
	private msg = inject(ToastService);
	private route = inject(ActivatedRoute);
	private destroyRef = inject(DestroyRef);
	speech = inject(SpeechService);
	initials = inject(AuthService).initials;

	private completed = false;

	history = this.state.history;
	qIndex = signal(0);
	phase = signal<Phase>('preparing');
	lastQuestion = '';
	manualAnswer = '';
	camOn = signal(true);

	started = signal(false);
	durationInput = signal<number | null>(30);
	langInput = signal<string>('vi-VN');
	private static readonly DEFAULT_MIN = 30;
	private static readonly MIN_MIN = 5;
	private static readonly MAX_MIN = 120;

	maxQuestions = 10;
	private endsAt = 0;
	private totalMs = 0;
	timeLeftMs = signal(0);
	private timer: any = null;

	clock = computed(() => {
		const ms = this.timeLeftMs();
		const m = Math.floor(ms / 60000),
			s = Math.floor((ms % 60000) / 1000);
		return `${m}:${String(s).padStart(2, '0')}`;
	});

	orbActive = computed(() => this.phase() === 'preparing' || this.phase() === 'ai-speaking');
	isRecording = computed(() => this.phase() === 'recording');

	question = computed(() => this.lastQuestion || 'Đang chuẩn bị câu hỏi đầu tiên…');

	private cfg = computed(() => this.state.config());
	jdTitle = computed(() => this.cfg()?.role || 'Buổi phỏng vấn');
	jdSubtitle = computed(() => `${this.cfg()?.level || ''} • Phỏng vấn với AI`.replace(/^ • /, ''));
	jdLogo = computed(() => (this.cfg()?.role || 'AI').trim().charAt(0).toUpperCase() || 'A');

	phaseTag = computed(
		() =>
			({
				preparing: 'Đang chuẩn bị câu hỏi…',
				'ai-speaking': 'AI đang hỏi',
				awaiting: 'Đến lượt bạn trả lời',
				recording: 'Đang lắng nghe câu trả lời của bạn',
				transcribing: 'AI đang xử lý câu trả lời…',
				scoring: 'Đang chấm điểm…',
			})[this.phase()],
	);
	phaseTagStyle = computed(() => {
		const p = this.phase();
		const [bg, c] = p === 'recording' ? ['rgba(52,211,153,.14)', '#34d399'] : p === 'transcribing' ? ['rgba(251,191,36,.14)', '#fbbf24'] : ['rgba(129,140,248,.16)', '#a5b4fc'];
		return `background:${bg};color:${c};`;
	});

	ngOnInit() {
		this.state.resetConversation();
		this.state.jdId.set(null);

		const id = this.route.snapshot.paramMap.get('id') || '';
		if (!id) {
			this.msg.warning('Không xác định được JD để phỏng vấn.');
			this.router.navigate(['/jds']);
			return;
		}
		this.api
			.jd(id)
			.pipe(takeUntilDestroyed(this.destroyRef))
			.subscribe({
				next: (jd) => {
					this.state.jdId.set(id);
					this.state.setConfig({
						jd: jd.body,
						role: jd.role || jd.title,
						level: jd.level,
						interviewType: 'mixed',
						durationMin: InterviewRoomComponent.DEFAULT_MIN,
						lang: this.langInput(),
					});
				},
				error: (e) => {
					this.msg.error('Không tải được JD: ' + errMsg(e));
					this.router.navigate(['/jds']);
				},
			});
	}

	begin() {
		if (this.started()) return;
		const cfg = this.state.config();
		if (!cfg) return;

		const raw = this.durationInput();
		let min = raw == null || !Number.isFinite(raw) || raw <= 0 ? InterviewRoomComponent.DEFAULT_MIN : Math.round(raw);
		min = Math.min(InterviewRoomComponent.MAX_MIN, Math.max(InterviewRoomComponent.MIN_MIN, min));

		this.state.setConfig({ ...cfg, durationMin: min, lang: this.langInput() });
		this.maxQuestions = min <= 15 ? 8 : min <= 20 ? 10 : min <= 40 ? 14 : 18;
		this.started.set(true);
		this.startTimer(min);
		this.askNext(true);
	}

	backToPreviousRoute() {
		this.location.back();
	}

	ngOnDestroy() {
		clearInterval(this.timer);
		this.speech.stopAudio();
		this.speech.cancelRecording();
		if (!this.completed) {
			this.state.resetConversation();
			this.state.jdId.set(null);
		}
	}

	private startTimer(min: number) {
		this.totalMs = min * 60000;
		this.endsAt = Date.now() + this.totalMs;
		this.timeLeftMs.set(this.totalMs);
		this.timer = setInterval(() => {
			const left = Math.max(0, this.endsAt - Date.now());
			this.timeLeftMs.set(left);
			if (left <= 0) {
				clearInterval(this.timer);
				this.end('⏰ Hết giờ!');
			}
		}, 250);
	}

	private async askNext(first = false) {
		if (this.qIndex() >= this.maxQuestions) {
			this.end('Đã hỏi đủ số câu.');
			return;
		}
		this.phase.set('preparing');
		const cfg = this.state.config()!;
		this.api
			.nextQuestion({
				jd: cfg.jd,
				role: cfg.role,
				level: cfg.level,
				interviewType: cfg.interviewType,
				lang: cfg.lang,
				first,
				history: this.history(),
			})
			.pipe(takeUntilDestroyed(this.destroyRef))
			.subscribe({
				next: async (r) => {
					const q = r.question;
					this.qIndex.update((n) => n + 1);
					this.lastQuestion = q;
					this.state.addTurn({ role: 'ai', text: q });
					this.scrollDown();
					await this.speak(q);
					this.phase.set('awaiting');
				},
				error: (e) => {
					this.msg.error('Lỗi tạo câu hỏi: ' + errMsg(e));
					this.phase.set('awaiting');
				},
			});
	}

	private async speak(text: string) {
		this.phase.set('ai-speaking');
		try {
			const cfg = this.state.config();
			const blob: Blob | undefined = await firstValue(this.api.tts(text));
			if (blob && blob.size > 0) await this.speech.speakBlob(blob);
			else await this.speech.speakBrowser(text, cfg?.lang);
		} catch {
			const cfg = this.state.config();
			await this.speech.speakBrowser(text, cfg?.lang);
		}
	}

	async onMic() {
		if (!this.speech.recordingSupported) return;
		const p = this.phase();
		if (p === 'awaiting') {
			try {
				await this.speech.startRecording();
				this.phase.set('recording');
			} catch (e) {
				this.msg.error('Không truy cập được micro: ' + errMsg(e));
				this.phase.set('awaiting');
			}
		} else if (p === 'recording') {
			this.phase.set('transcribing');
			const rec = await this.speech.stopRecording();
			if (!rec) {
				this.msg.warning('Không ghi được âm thanh.');
				this.phase.set('awaiting');
				return;
			}

			const cfg = this.state.config()!;
			const expectQuestion = this.qIndex() < this.maxQuestions;
			this.api
				.turn(rec.blob, rec.mime, {
					jd: cfg.jd,
					role: cfg.role,
					level: cfg.level,
					interviewType: cfg.interviewType,
					lang: cfg.lang,
					history: this.history(),
					expectQuestion,
				})
				.pipe(takeUntilDestroyed(this.destroyRef))
				.subscribe({
					next: async (r) => {
						this.state.addTurn({ role: 'user', text: (r.answer || '').trim() || '(không nghe rõ)' });
						this.scrollDown();

						if (!expectQuestion || !r.question) {
							this.end('Đã hỏi đủ số câu.');
							return;
						}
						this.qIndex.update((n) => n + 1);
						this.lastQuestion = r.question;
						this.state.addTurn({ role: 'ai', text: r.question });
						this.scrollDown();
						await this.speak(r.question);
						this.phase.set('awaiting');
					},
					error: (e) => {
						this.msg.error('Lỗi xử lý câu trả lời: ' + errMsg(e));
						this.phase.set('awaiting');
					},
				});
		}
	}

	sendManual() {
		this.submit(this.manualAnswer.trim());
		this.manualAnswer = '';
	}

	private submit(text: string) {
		if (!text) {
			this.msg.warning('Chưa nhận được câu trả lời.');
			this.phase.set('awaiting');
			return;
		}
		this.state.addTurn({ role: 'user', text });
		this.scrollDown();
		this.askNext(false);
	}

	replay() {
		if (this.lastQuestion) this.speak(this.lastQuestion);
	}

	skip() {
		this.state.addTurn({ role: 'user', text: '(Bỏ qua câu hỏi)' });
		this.askNext(false);
	}

	async end(reason: string) {
		if (this.phase() === 'scoring') return;
		clearInterval(this.timer);
		this.speech.stopAudio();
		if (this.phase() === 'recording') {
			this.speech.cancelRecording();
		} else if (this.manualAnswer.trim()) {
			this.state.addTurn({ role: 'user', text: this.manualAnswer.trim() });
			this.manualAnswer = '';
		}
		const pairs = this.state.qaPairs();
		if (pairs.length === 0) {
			this.msg.warning('Chưa có câu trả lời để chấm điểm.');
			this.router.navigate(['/jds']);
			return;
		}

		this.phase.set('scoring');
		const cfg = this.state.config()!;
		this.api
			.score({ role: cfg.role, level: cfg.level, qa: pairs })
			.pipe(takeUntilDestroyed(this.destroyRef))
			.subscribe({
				next: (s) => {
					this.state.score.set(s);
					this.api
						.saveSession({
							jdId: this.state.jdId() ?? undefined,
							role: cfg.role,
							level: cfg.level,
							interviewType: cfg.interviewType,
							title: cfg.role,
							durationMin: cfg.durationMin,
							qa: pairs,
							score: s,
						})
						.pipe(takeUntilDestroyed(this.destroyRef))
						.subscribe({ error: () => {} });
					this.completed = true;
					this.router.navigate(['/report']);
				},
				error: (e) => {
					this.msg.error('Lỗi chấm điểm: ' + errMsg(e));
					this.phase.set('awaiting');
				},
			});
	}

	private scrollDown() {
		setTimeout(() => {
			const el = document.querySelector('.transcript-scroll') as HTMLElement | null;
			if (el) el.scrollTop = el.scrollHeight;
		}, 50);
	}
}

function firstValue<T>(obs: { subscribe: Function }): Promise<T> {
	return new Promise((resolve, reject) => {
		let done = false;
		(obs as any).subscribe({
			next: (v: T) => {
				done = true;
				resolve(v);
			},
			error: (e: any) => reject(e),
			complete: () => {
				if (!done) resolve(undefined as any);
			},
		});
	});
}

function errMsg(e: any): string {
	return e?.error?.error || e?.error?.message || e?.message || 'Không xác định';
}
