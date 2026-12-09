import { DatePipe } from '@angular/common';
import { Component, inject, OnInit, signal } from '@angular/core';
import { ApiService, messageErreur } from '../../core/api.service';
import { AppelIa } from '../../core/modeles';

/** Transparence : liste des derniers appels au modele (sans leur contenu). */
@Component({
  selector: 'app-journal-ia',
  imports: [DatePipe],
  template: `
    <div class="page-entete">
      <div>
        <h1>Journal des appels IA</h1>
        <p>Chaque appel au modele est trace : fonctionnalite, version du prompt, duree et resultat.
          Le contenu des echanges n'est pas conserve.</p>
      </div>
      <button class="btn btn-secondaire" type="button" (click)="charger()">Actualiser</button>
    </div>

    @if (erreur()) {
      <div class="message message-erreur">{{ erreur() }}</div>
    }

    <section class="carte">
      <table>
        <thead>
          <tr><th>Date</th><th>Fonctionnalite</th><th class="masquer-mobile">Modele</th><th>Prompt</th>
            <th class="cellule-droite">Duree</th><th>Resultat</th></tr>
        </thead>
        <tbody>
          @for (a of appels(); track a.id) {
            <tr>
              <td class="petit">{{ a.dateAppel | date: 'dd/MM HH:mm:ss' }}</td>
              <td>{{ a.fonctionnalite }}</td>
              <td class="masquer-mobile doux petit">{{ a.modele }}</td>
              <td class="petit">v{{ a.versionPrompt }}</td>
              <td class="cellule-droite petit">{{ a.dureeMs }} ms</td>
              <td>
                @switch (a.statut) {
                  @case ('SUCCES') { <span class="pastille pastille-manuelle">Succes</span> }
                  @case ('REPONSE_INVALIDE') { <span class="pastille erreur">Sortie invalide</span> }
                  @default { <span class="pastille erreur">{{ a.typeErreur }}</span> }
                }
              </td>
            </tr>
          } @empty {
            <tr><td colspan="6" class="doux">Aucun appel pour le moment.</td></tr>
          }
        </tbody>
      </table>
    </section>
  `,
  styles: `.erreur { background: var(--danger-clair); color: var(--danger); }`,
})
export class JournalIa implements OnInit {
  private readonly api = inject(ApiService);
  readonly appels = signal<AppelIa[]>([]);
  readonly erreur = signal<string | null>(null);

  ngOnInit(): void {
    this.charger();
  }

  charger(): void {
    this.api.journalIa().subscribe({
      next: (a) => this.appels.set(a),
      error: (e) => this.erreur.set(messageErreur(e)),
    });
  }
}
