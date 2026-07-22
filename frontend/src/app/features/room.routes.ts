import { Routes } from '@angular/router';
import { authGuard } from '../core/guards/auth.guard';

/**
 * Module Phòng phỏng vấn (toàn màn hình, cần đăng nhập):
 * - /interview/:id: phòng phỏng vấn voice-to-voice cho JD tương ứng (InterviewRoomComponent)
 */
export const ROOM_ROUTES: Routes = [
  {
    path: 'interview/:id',
    canActivate: [authGuard],
    loadComponent: () => import('./interview-room/interview-room.component').then((m) => m.InterviewRoomComponent),
  },
];
