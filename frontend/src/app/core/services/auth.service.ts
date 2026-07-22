import { Injectable, computed, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, tap } from 'rxjs';
import { environment } from '../../../environments/environment';

export interface AuthUser { email: string; name: string; }
interface AuthResponse { token: string; email: string; name: string; }

const TOKEN_KEY = 'jdai_token';
const REFRESH_KEY = 'jdai_refresh'; // legacy — chỉ để dọn dẹp
const USER_KEY = 'jdai_user';

/**
 * Refresh token nằm trong httpOnly cookie (backend set) — JS không đọc được, XSS không đánh cắp được.
 * Các call /auth/* dùng withCredentials để trình duyệt gửi/nhận cookie.
 */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private http = inject(HttpClient);
  private base = environment.apiBaseUrl;

  readonly token = signal<string | null>(read(TOKEN_KEY));
  readonly user = signal<AuthUser | null>(readUser());
  readonly isLoggedIn = computed(() => !!this.token());

  /** Tên viết tắt của user đăng nhập (VD "Minh Lê" -> "ML", "Phú" -> "P"). */
  readonly initials = computed(() => {
    const raw = (this.user()?.name || this.user()?.email || 'U').trim();
    const parts = raw.split(/\s+/).filter(Boolean);
    const s = parts.length >= 2 ? parts[0][0] + parts[parts.length - 1][0] : raw.charAt(0);
    return s.toUpperCase();
  });

  login(email: string, password: string): Observable<AuthResponse> {
    return this.http.post<AuthResponse>(`${this.base}/auth/login`, { email, password }, { withCredentials: true }).pipe(
      tap((r) => this.persist(r)),
    );
  }

  register(email: string, password: string, name?: string): Observable<AuthResponse> {
    return this.http.post<AuthResponse>(`${this.base}/auth/register`, { email, password, name }, { withCredentials: true }).pipe(
      tap((r) => this.persist(r)),
    );
  }

  /** Đổi refresh token (httpOnly cookie) lấy access token mới. */
  refresh(): Observable<AuthResponse> {
    return this.http.post<AuthResponse>(`${this.base}/auth/refresh`, {}, { withCredentials: true }).pipe(
      tap((r) => this.persist(r)),
    );
  }

  logout(): void {
    // báo backend thu hồi refresh token (cookie) + xoá cookie; không chờ kết quả
    this.http.post(`${this.base}/auth/logout`, {}, { withCredentials: true }).subscribe({ error: () => {} });
    this.clear();
  }

  clear(): void {
    this.token.set(null);
    this.user.set(null);
    try {
      localStorage.removeItem(TOKEN_KEY);
      localStorage.removeItem(REFRESH_KEY);
      localStorage.removeItem(USER_KEY);
    } catch { /* ignore */ }
  }

  getToken(): string | null {
    return this.token();
  }

  private persist(r: AuthResponse): void {
    this.token.set(r.token);
    const u: AuthUser = { email: r.email, name: r.name };
    this.user.set(u);
    try {
      localStorage.setItem(TOKEN_KEY, r.token);
      localStorage.removeItem(REFRESH_KEY); // dọn token cũ còn sót từ bản trước
      localStorage.setItem(USER_KEY, JSON.stringify(u));
    } catch { /* ignore */ }
  }
}

function read(k: string): string | null {
  try { return localStorage.getItem(k); } catch { return null; }
}
function readUser(): AuthUser | null {
  try { const s = localStorage.getItem(USER_KEY); return s ? JSON.parse(s) : null; } catch { return null; }
}
