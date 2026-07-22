import { Routes } from '@angular/router';

/** Các trang nằm trong MainLayout (có sidebar). */
export const SHELL_ROUTES: Routes = [
  {
    path: 'dashboard',
    loadComponent: () => import('../../features/dashboard/dashboard.component').then((m) => m.DashboardComponent),
  },
  {
    path: 'jds',
    loadComponent: () => import('../../features/jd-list/jd-list.component').then((m) => m.JdListComponent),
  },
  {
    path: 'knowledge/:id',
    loadComponent: () =>
      import('../../features/knowledge-summary/knowledge-summary.component').then((m) => m.KnowledgeSummaryComponent),
  },
  {
    path: 'interviews',
    loadComponent: () => import('../../features/interviews/interviews.component').then((m) => m.InterviewsComponent),
  },
  {
    path: 'report',
    loadComponent: () => import('../../features/report/report.component').then((m) => m.ReportComponent),
  },
  {
    path: 'report/:id',
    loadComponent: () => import('../../features/report/report.component').then((m) => m.ReportComponent),
  },
];
