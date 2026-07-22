import { Routes } from '@angular/router';
import { authGuard } from './core/guards/auth.guard';
import { MainLayoutComponent } from './shared/layout/main-layout.component';
import { SHELL_ROUTES } from './shared/layout/shell.routes';
import { AUTH_ROUTES } from './features/auth.routes';
import { ROOM_ROUTES } from './features/room.routes';

export const routes: Routes = [
	{ path: '', pathMatch: 'full', redirectTo: 'dashboard' },

	// Auth (public)
	...AUTH_ROUTES,

	{
		path: '',
		component: MainLayoutComponent,
		canActivate: [authGuard],
		children: SHELL_ROUTES,
	},

	...ROOM_ROUTES,

	{ path: '**', redirectTo: 'dashboard' },
];
