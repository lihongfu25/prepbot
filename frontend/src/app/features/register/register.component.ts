import { Component, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router, RouterModule } from '@angular/router';
import { AuthService } from '../../core/services/auth.service';

@Component({
  selector: 'app-register',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterModule],
  templateUrl: './register.component.html',
})
export class RegisterComponent {
  private router = inject(Router);
  private destroyRef = inject(DestroyRef);
  private auth = inject(AuthService);

  name = '';
  email = '';
  password = '';
  confirm = '';
  agree = false;
  showPw = signal(false);
  loading = signal(false);
  error = signal('');

  submit() {
    if (this.loading()) return;
    const name = this.name.trim();
    const email = this.email.trim();
    if (!name) {
      this.error.set('Vui lòng nhập họ tên.');
      return;
    }
    if (!email) {
      this.error.set('Vui lòng nhập email hợp lệ.');
      return;
    }
    if (this.password.length < 8) {
      this.error.set('Mật khẩu tối thiểu 8 ký tự.');
      return;
    }
    if (this.password !== this.confirm) {
      this.error.set('Mật khẩu nhập lại không khớp.');
      return;
    }
    if (!this.agree) {
      this.error.set('Vui lòng đồng ý với Điều khoản & Chính sách.');
      return;
    }
    this.error.set('');
    this.loading.set(true);
    this.auth.register(email, this.password, name).pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: () => this.router.navigate(['/dashboard']),
      error: (e) => {
        this.error.set(e?.error?.error || 'Đăng ký thất bại.');
        this.loading.set(false);
      },
    });
  }

  social() {
    this.error.set('Đăng ký mạng xã hội chưa khả dụng — dùng email & mật khẩu.');
  }
}
