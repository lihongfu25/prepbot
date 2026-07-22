import { Injectable, signal } from '@angular/core';

export type ToastType = 'info' | 'success' | 'warning' | 'error';
export interface Toast { id: number; text: string; type: ToastType; }

/** Toast nhẹ thay cho NzMessageService (không phụ thuộc Ng Zorro). */
@Injectable({ providedIn: 'root' })
export class ToastService {
  readonly toasts = signal<Toast[]>([]);
  private seq = 0;

  show(text: string, type: ToastType = 'info'): void {
    const id = ++this.seq;
    this.toasts.update((t) => [...t, { id, text, type }]);
    setTimeout(() => this.dismiss(id), 3500);
  }

  info(t: string) { this.show(t, 'info'); }
  success(t: string) { this.show(t, 'success'); }
  warning(t: string) { this.show(t, 'warning'); }
  error(t: string) { this.show(t, 'error'); }

  dismiss(id: number): void {
    this.toasts.update((t) => t.filter((x) => x.id !== id));
  }
}
