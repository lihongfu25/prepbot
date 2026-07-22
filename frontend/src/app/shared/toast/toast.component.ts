import { Component, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ToastService } from '../../core/services/toast.service';

@Component({
  selector: 'app-toast',
  standalone: true,
  imports: [CommonModule],
  templateUrl: './toast.component.html',
})
export class ToastComponent {
  private svc = inject(ToastService);
  toasts = this.svc.toasts;

  style(type: string): string {
    const map: Record<string, string> = {
      info: 'background:#0f172a;color:#fff;',
      success: 'background:#16a34a;color:#fff;',
      warning: 'background:#ea7317;color:#fff;',
      error: 'background:#e11d69;color:#fff;',
    };
    return map[type] || map['info'];
  }

  dismiss(id: number) {
    this.svc.dismiss(id);
  }
}
