import { Component, inject, OnInit, signal } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { Assistant } from '../assistant/assistant';
import { ApiService } from '../core/api.service';
import { AuthService } from '../core/auth.service';
import { StatutIa } from '../core/modeles';

/** Mise en page de l'espace client : menu, en-tete, contenu, et assistant flottant. */
@Component({
  selector: 'app-shell',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, Assistant],
  template: `
    <div class="cadre">
      <nav class="menu" aria-label="Menu principal">
        <div class="marque">B<span>IA</span> <strong>Banque IA</strong></div>
        <a routerLink="/tableau-de-bord" routerLinkActive="actif">Tableau de bord</a>
        <a routerLink="/operations" routerLinkActive="actif">Operations</a>
        <a routerLink="/analyse" routerLinkActive="actif">Analyse IA</a>
        <a routerLink="/journal-ia" routerLinkActive="actif">Journal IA</a>
        <div class="espace"></div>
        <div class="statut-ia petit">
          @if (statutIa(); as s) {
            <span class="point" [class.ok]="s.disponible"></span>
            {{ s.disponible ? 'IA active (' + s.modele + ')' : 'IA non configuree' }}
          }
        </div>
      </nav>

      <div class="principal">
        <header class="entete">
          <span class="doux">Bonjour, <strong>{{ auth.utilisateur()?.prenom }}</strong></span>
          <button class="btn btn-secondaire" type="button" (click)="auth.deconnecter()">Se deconnecter</button>
        </header>
        <main class="contenu">
          @if (statutIa() && !statutIa()!.disponible) {
            <div class="message message-alerte">
              La cle de l'IA n'est pas configuree : la categorisation utilise les regles de secours
              et l'assistant est indisponible. Voir le README pour definir GEMINI_API_KEY.
            </div>
          }
          <router-outlet />
        </main>
      </div>
    </div>
    <app-assistant />
  `,
  styles: `
    .cadre { display: grid; grid-template-columns: 230px 1fr; min-height: 100vh; }
    .menu {
      background: var(--marine); color: #fff; padding: 1.25rem 0.9rem; display: flex; flex-direction: column;
      gap: 0.25rem; position: sticky; top: 0; height: 100vh;
      a {
        color: #c9d3e6; text-decoration: none; padding: 0.6rem 0.8rem; border-radius: 8px; font-weight: 500;
        &:hover { background: rgba(255, 255, 255, 0.08); color: #fff; }
        &.actif { background: rgba(255, 255, 255, 0.14); color: #fff; }
      }
    }
    .marque {
      font-weight: 800; margin: 0 0.5rem 1.25rem; font-size: 1.05rem;
      span { color: #9fe3cd; font-size: 0.7rem; margin-right: 0.4rem; }
    }
    .statut-ia { color: #c9d3e6; padding: 0.5rem; display: flex; align-items: center; gap: 0.4rem; }
    .point { width: 8px; height: 8px; border-radius: 50%; background: #e0a43a; &.ok { background: #3dd6a3; } }
    .principal { min-width: 0; }
    .entete {
      display: flex; justify-content: flex-end; align-items: center; gap: 1rem; padding: 0.8rem 2rem;
      background: #fff; border-bottom: 1px solid var(--bord);
    }
    .contenu { padding: 1.75rem 2rem 6rem; max-width: 1200px; }
    @media (max-width: 820px) {
      .cadre { grid-template-columns: 1fr; }
      .menu { position: static; height: auto; flex-direction: row; flex-wrap: wrap; align-items: center; }
      .marque { margin-bottom: 0; }
      .contenu { padding: 1rem 1rem 6rem; }
    }
  `,
})
export class Shell implements OnInit {
  protected readonly auth = inject(AuthService);
  private readonly api = inject(ApiService);
  readonly statutIa = signal<StatutIa | null>(null);

  ngOnInit(): void {
    this.api.statutIa().subscribe({ next: (s) => this.statutIa.set(s), error: () => this.statutIa.set(null) });
  }
}
