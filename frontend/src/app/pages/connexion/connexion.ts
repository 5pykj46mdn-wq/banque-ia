import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { messageErreur } from '../../core/api.service';
import { AuthService } from '../../core/auth.service';

@Component({
  selector: 'app-connexion',
  imports: [FormsModule],
  template: `
    <main class="fond">
      <section class="carte boite">
        <div class="logo">B<span>IA</span></div>
        <h1>Banque IA</h1>
        <p class="doux">Votre espace client, avec un assistant intelligent.</p>

        @if (erreur()) {
          <div class="message message-erreur" role="alert">{{ erreur() }}</div>
        }

        <form (ngSubmit)="connecter()">
          <div class="champ">
            <label for="email">E-mail</label>
            <input id="email" name="email" type="email" autocomplete="username" required
                   [ngModel]="email()" (ngModelChange)="email.set($event)" />
          </div>
          <div class="champ">
            <label for="mdp">Mot de passe</label>
            <input id="mdp" name="mdp" type="password" autocomplete="current-password" required
                   [ngModel]="motDePasse()" (ngModelChange)="motDePasse.set($event)" />
          </div>
          <button class="btn large" type="submit" [disabled]="enCours() || !email() || !motDePasse()">
            {{ enCours() ? 'Connexion...' : 'Se connecter' }}
          </button>
        </form>

        <p class="petit doux demo">
          Compte de demonstration : <strong>demo&#64;banque-ia.tn</strong> / <strong>Demo2026!</strong>
        </p>
      </section>
    </main>
  `,
  styles: `
    .fond {
      min-height: 100vh; display: grid; place-items: center; padding: 1rem;
      background: linear-gradient(135deg, var(--marine) 0%, var(--marine-clair) 60%, var(--ia) 140%);
    }
    .boite { width: 100%; max-width: 400px; padding: 2rem; }
    .logo {
      width: 52px; height: 52px; border-radius: 14px; background: var(--marine); color: #fff;
      display: grid; place-items: center; font-weight: 800; font-size: 1.2rem; margin-bottom: 1rem;
      span { color: #9fe3cd; font-size: 0.8rem; margin-left: 1px; }
    }
    .large { width: 100%; justify-content: center; margin-top: 0.5rem; }
    .demo { margin: 1.25rem 0 0; text-align: center; }
  `,
})
export class Connexion {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  readonly email = signal('');
  readonly motDePasse = signal('');
  readonly enCours = signal(false);
  readonly erreur = signal<string | null>(null);

  connecter(): void {
    this.enCours.set(true);
    this.erreur.set(null);
    this.auth.connecter(this.email().trim(), this.motDePasse()).subscribe({
      next: () => this.router.navigate(['/tableau-de-bord']),
      error: (e) => {
        this.erreur.set(messageErreur(e));
        this.enCours.set(false);
      },
    });
  }
}
