import { Routes } from '@angular/router';
import { authGuard } from './core/auth.guard';

export const routes: Routes = [
  {
    path: 'connexion',
    title: 'Connexion - Banque IA',
    loadComponent: () => import('./pages/connexion/connexion').then((m) => m.Connexion),
  },
  {
    path: '',
    canActivate: [authGuard],
    loadComponent: () => import('./shell/shell').then((m) => m.Shell),
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'tableau-de-bord' },
      {
        path: 'tableau-de-bord',
        title: 'Tableau de bord - Banque IA',
        loadComponent: () => import('./pages/tableau-de-bord/tableau-de-bord').then((m) => m.TableauDeBord),
      },
      {
        path: 'operations',
        title: 'Operations - Banque IA',
        loadComponent: () => import('./pages/transactions/transactions').then((m) => m.Transactions),
      },
      {
        path: 'analyse',
        title: 'Analyse IA - Banque IA',
        loadComponent: () => import('./pages/analyse/analyse').then((m) => m.Analyse),
      },
      {
        path: 'journal-ia',
        title: 'Journal IA - Banque IA',
        loadComponent: () => import('./pages/journal-ia/journal-ia').then((m) => m.JournalIa),
      },
    ],
  },
  { path: '**', redirectTo: '' },
];
