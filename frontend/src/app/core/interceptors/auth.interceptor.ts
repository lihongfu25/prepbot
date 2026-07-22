import { inject } from '@angular/core';
import { HttpInterceptorFn } from '@angular/common/http';
import { Router } from '@angular/router';
import { Observable, catchError, finalize, map, shareReplay, switchMap, throwError } from 'rxjs';
import { AuthService } from '../services/auth.service';

// Single-flight: nhiều request cùng gặp 401 sẽ dùng chung 1 lần refresh.
let refreshInFlight: Observable<string> | null = null;

/** Gắn access token; khi 401 -> tự refresh (1 lần) rồi retry; refresh lỗi -> đăng xuất. */
export const authInterceptor: HttpInterceptorFn = (req, next) => {
	const auth = inject(AuthService);
	const router = inject(Router);

	const isAuthCall = ['/auth/login', '/auth/register', '/auth/refresh', '/auth/logout'].some((p) => req.url.includes(p));

	const authed = (token: string | null) => (token && !isAuthCall ? req.clone({ setHeaders: { Authorization: `Bearer ${token}` } }) : req);

	return next(authed(auth.getToken())).pipe(
		catchError((err) => {
			// refresh token nằm trong httpOnly cookie — chỉ cần đang đăng nhập là thử refresh
			if (err?.status !== 401 || isAuthCall || !auth.isLoggedIn()) {
				return throwError(() => err);
			}

			if (!refreshInFlight) {
				refreshInFlight = auth.refresh().pipe(
					map((r) => r.token),
					catchError((e) => {
						auth.clear();
						router.navigate(['/login']);
						return throwError(() => e);
					}),
					finalize(() => {
						refreshInFlight = null;
					}),
					shareReplay(1),
				);
			}

			return refreshInFlight.pipe(switchMap((newToken) => next(req.clone({ setHeaders: { Authorization: `Bearer ${newToken}` } }))));
		}),
	);
};
