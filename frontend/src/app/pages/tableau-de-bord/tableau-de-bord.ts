import { DatePipe } from '@angular/common';
import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';
import { ApiService, messageErreur } from '../../core/api.service';
import { AuthService } from '../../core/auth.service';
import { moisCourant, nomMois, tnd } from '../../core/format';
import { BilanMensuel, Compte, Operation } from '../../core/modeles';

@Component({
  selector: 'app-tableau-de-bord',
  imports: [RouterLink, DatePipe],
  template: `
    <div class="page-entete">
      <div>
        <h1>Bonjour {{ auth.utilisateur()?.prenom }}</h1>
        <p>Voici la situation de vos comptes en {{ libelleMois }}.</p>
      </div>
    </div>

    @if (erreur()) {
      <div class="message message-erreur">{{ erreur() }}</div>
    }

    @if (chargement()) {
      <p class="chargement">Chargement...</p>
    } @else {
      <div class="grille">
        @for (c of comptes(); track c.id) {
          <article class="carte compte">
            <span class="pastille">{{ c.type === 'COURANT' ? 'Compte courant' : 'Epargne' }}</span>
            <h2>{{ c.libelle }}</h2>
            <p class="doux petit">{{ masquer(c.numero) }}</p>
            <p class="solde montant">{{ tnd(c.solde) }}</p>
          </article>
        }
        @if (bilan(); as b) {
          <article class="carte">
            <span class="pastille">Ce mois-ci</span>
            <div class="ligne resume">
              <div><p class="doux petit">Revenus</p><p class="montant credit">{{ tnd(b.statistiques.revenus) }}</p></div>
              <div><p class="doux petit">Depenses</p><p class="montant">{{ tnd(b.statistiques.depenses) }}</p></div>
            </div>
            <a routerLink="/analyse" class="btn btn-ia">Voir l'analyse IA</a>
          </article>
        }
      </div>

      <section class="carte dernieres">
        <div class="ligne">
          <h2>Dernieres operations</h2>
          <span class="espace"></span>
          <a routerLink="/operations">Tout voir</a>
        </div>
        @if (nbNonClassees() > 0) {
          <div class="message message-info">
            {{ nbNonClassees() }} operation(s) ne sont pas encore classees.
            <a routerLink="/operations">Les classer avec l'IA</a>
          </div>
        }
        <table>
          <tbody>
            @for (o of dernieres(); track o.id) {
              <tr>
                <td class="doux petit">{{ o.date | date: 'dd/MM' }}</td>
                <td>{{ o.libelle }}</td>
                <td class="masquer-mobile">
                  @if (o.categorieLibelle) {
                    <span class="pastille">{{ o.categorieLibelle }}</span>
                  }
                </td>
                <td class="cellule-droite montant" [class.credit]="o.montant > 0">{{ tnd(o.montant) }}</td>
              </tr>
            } @empty {
              <tr><td class="doux">Aucune operation.</td></tr>
            }
          </tbody>
        </table>
      </section>
    }
  `,
  styles: `
    .compte h2 { margin-top: 0.6rem; }
    .solde { font-size: 1.6rem; margin: 0.5rem 0 0; color: var(--marine); }
    .resume { gap: 2rem; margin: 0.75rem 0 1rem; p { margin: 0; } }
    .dernieres { margin-top: 1.25rem; }
  `,
})
export class TableauDeBord implements OnInit {
  protected readonly auth = inject(AuthService);
  private readonly api = inject(ApiService);

  readonly comptes = signal<Compte[]>([]);
  readonly operations = signal<Operation[]>([]);
  readonly bilan = signal<BilanMensuel | null>(null);
  readonly chargement = signal(true);
  readonly erreur = signal<string | null>(null);

  readonly dernieres = computed(() => this.operations().slice(0, 8));
  readonly nbNonClassees = computed(() => this.operations().filter((o) => !o.categorie).length);

  readonly libelleMois = nomMois(moisCourant());
  readonly tnd = tnd;

  ngOnInit(): void {
    forkJoin({
      comptes: this.api.comptes(),
      operations: this.api.operations({ mois: moisCourant() }),
      bilan: this.api.bilanMensuel(moisCourant(), false),
    }).subscribe({
      next: (r) => {
        this.comptes.set(r.comptes);
        this.operations.set(r.operations);
        this.bilan.set(r.bilan);
        this.chargement.set(false);
      },
      error: (e) => {
        this.erreur.set(messageErreur(e));
        this.chargement.set(false);
      },
    });
  }

  masquer(numero: string): string {
    return '**** ' + numero.slice(-4);
  }
}
