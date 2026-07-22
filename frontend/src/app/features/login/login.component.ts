import { Component, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router, RouterModule } from '@angular/router';
import { AuthService } from '../../core/services/auth.service';

@Component({
  selector: 'app-login',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterModule],
  templateUrl: './login.component.html',
})
export class LoginComponent {
  private router = inject(Router);
  private destroyRef = inject(DestroyRef);
  private auth = inject(AuthService);

  email = '';
  password = '';
  remember = true;
  showPw = signal(false);
  loading = signal(false);
  error = signal('');

  submit() {
    if (this.loading()) return;
    const email = this.email.trim();
    if (!email || this.password.length < 6) {
      this.error.set('Nhập email hợp lệ và mật khẩu tối thiểu 6 ký tự.');
      return;
    }
    this.error.set('');
    this.loading.set(true);
    // /login tự tạo tài khoản nếu chưa tồn tại (tiện cho demo).
    this.auth.login(email, this.password).pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: () => this.router.navigate(['/dashboard']),
      error: (e) => {
        this.error.set(e?.error?.error || 'Đăng nhập thất bại.');
        this.loading.set(false);
      },
    });
  }

  social() {
    this.error.set('Đăng nhập mạng xã hội chưa khả dụng — dùng email & mật khẩu.');
  }
}
