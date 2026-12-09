import { HttpClient } from '@angular/common/http';
import { computed, inject, Injectable, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Observable, tap } from 'rxjs';
import { ConnexionReponse, Utilisateur } from './modeles';

const CLE_SESSION = 'banque-ia.session';

interface Session {
  jeton: string;
  expireLe: number;
  utilisateur: Utilisateur;
}

/**
 * Garde la session dans sessionStorage (effacee a la fermeture de l'onglet) :
 * le jeton expire de toute facon apres 15 minutes cote serveur.
 */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);

  private readonly session = signal<Session | null>(this.lireSession());

  readonly utilisateur = computed(() => this.session()?.utilisateur ?? null);
  readonly estConnecte = computed(() => {
    const s = this.session();
    return s !== null && s.expireLe > Date.now();
  });

  jeton(): string | null {
    return this.estConnecte() ? this.session()!.jeton : null;
  }

  connecter(email: string, motDePasse: string): Observable<ConnexionReponse> {
    return this.http.post<ConnexionReponse>('/api/auth/connexion', { email, motDePasse }).pipe(
      tap((r) => {
        const s: Session = {
          jeton: r.jeton,
          expireLe: Date.now() + r.expireDansSecondes * 1000,
          utilisateur: r.utilisateur,
        };
        this.ecrireSession(s);
        this.session.set(s);
      }),
    );
  }

  deconnecter(): void {
    this.ecrireSession(null);
    this.session.set(null);
    this.router.navigate(['/connexion']);
  }

  private lireSession(): Session | null {
    try {
      const brut = sessionStorage.getItem(CLE_SESSION);
      const s = brut ? (JSON.parse(brut) as Session) : null;
      return s && s.expireLe > Date.now() ? s : null;
    } catch {
      return null;
    }
  }

  private ecrireSession(s: Session | null): void {
    try {
      if (s) {
        sessionStorage.setItem(CLE_SESSION, JSON.stringify(s));
      } else {
        sessionStorage.removeItem(CLE_SESSION);
      }
    } catch {
      // stockage indisponible (navigation privee stricte) : la session reste en memoire
    }
  }
}
