import { Routes } from '@angular/router';

export const routes: Routes = [
  { path: '', pathMatch: 'full', redirectTo: 'jd' },
  {
    path: 'jd',
    loadComponent: () =>
      import('./features/jd-input/jd-input.component').then((m) => m.JdInputComponent),
  },
  {
    path: 'interview',
    loadComponent: () =>
      import('./features/interview-room/interview-room.component').then((m) => m.InterviewRoomComponent),
  },
  {
    path: 'report',
    loadComponent: () =>
      import('./features/report/report.component').then((m) => m.ReportComponent),
  },
  { path: '**', redirectTo: 'jd' },
];
