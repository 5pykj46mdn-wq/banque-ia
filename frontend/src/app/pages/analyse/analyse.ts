import { DecimalPipe } from '@angular/common';
import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { ApiService, messageErreur } from '../../core/api.service';
import { decalerMois, moisCourant, nomMois, tnd } from '../../core/format';
import { BilanMensuel } from '../../core/modeles';

/**
 * Module 1 (suite) - Bilan mensuel. Les chiffres viennent du back-end ;
 * l'IA redige seulement le texte (resume, constats, conseils).
 */
@Component({
  selector: 'app-analyse',
  imports: [DecimalPipe],
  template: `
    <div class="page-entete">
      <div>
        <h1>Analyse de vos depenses</h1>
        <p>Statistiques calculees par la banque, commentees par l'IA.</p>
      </div>
      <div class="ligne">
        <button class="btn btn-lien" type="button" (click)="changerMois(-1)" aria-label="Mois precedent">&#8249;</button>
        <strong class="mois">{{ nomMois(mois()) }}</strong>
        <button class="btn btn-lien" type="button" (click)="changerMois(1)" aria-label="Mois suivant"
                [disabled]="mois() >= moisMax">&#8250;</button>
      </div>
    </div>

    @if (erreur()) {
      <div class="message message-erreur">{{ erreur() }}</div>
    }

    @if (bilan(); as b) {
      <div class="grille">
        <div class="carte chiffre"><p class="doux petit">Revenus</p><p class="montant credit">{{ tnd(b.statistiques.revenus) }}</p></div>
        <div class="carte chiffre">
          <p class="doux petit">Depenses</p>
          <p class="montant">{{ tnd(b.statistiques.depenses) }}</p>
          @if (evolution() !== null) {
            <p class="petit" [class.hausse]="evolution()! > 0" [class.baisse]="evolution()! <= 0">
              {{ evolution()! > 0 ? '+' : '' }}{{ evolution() | number: '1.0-0' }} % vs mois precedent
            </p>
          }
        </div>
        <div class="carte chiffre"><p class="doux petit">Solde du mois</p><p class="montant" [class.credit]="b.statistiques.solde >= 0">{{ tnd(b.statistiques.solde) }}</p></div>
      </div>

      <div class="grille-2 bas">
        <section class="carte">
          <h2>Depenses par categorie</h2>
          @if (b.statistiques.nbNonClassees > 0) {
            <p class="petit doux">{{ b.statistiques.nbNonClassees }} operation(s) non classee(s) comptee(s) dans "Autre".</p>
          }
          <ul class="barres">
            @for (d of b.statistiques.parCategorie; track d.categorie) {
              <li>
                <div class="ligne"><span>{{ d.libelle }}</span><span class="espace"></span>
                  <span class="montant">{{ tnd(d.montant) }}</span><span class="doux petit part">{{ d.part * 100 | number: '1.0-0' }} %</span></div>
                <div class="piste"><div class="barre" [style.width.%]="d.part * 100"></div></div>
              </li>
            } @empty {
              <li class="doux">Aucune depense ce mois-ci.</li>
            }
          </ul>
        </section>

        <section class="carte ia">
          <div class="ligne">
            <h2>Bilan redige par l'IA</h2>
            <span class="espace"></span>
            <span class="pastille pastille-ia">IA generative</span>
          </div>

          @if (b.analyseIa; as t) {
            @if (t.alerte) {
              <div class="message message-alerte">{{ t.alerte }}</div>
            }
            <p>{{ t.resume }}</p>
            <h3>Points cles</h3>
            <ul>
              @for (p of t.pointsCles; track $index) { <li>{{ p }}</li> }
            </ul>
            <h3>Conseils</h3>
            @for (c of t.conseils; track $index) {
              <div class="conseil"><strong>{{ c.titre }}</strong><p class="petit">{{ c.detail }}</p></div>
            }
            <p class="petit doux">Texte genere par une IA a partir de vos totaux : il peut contenir des imprecisions.</p>
          } @else {
            @if (b.messageIa) {
              <div class="message message-alerte">{{ b.messageIa }}</div>
            }
            <p class="doux">L'IA analyse vos totaux du mois (aucun libelle ni donnee personnelle n'est envoye)
              et redige un bilan avec des conseils.</p>
            <button class="btn btn-ia" type="button" (click)="genererBilan()" [disabled]="iaEnCours()">
              {{ iaEnCours() ? 'Redaction en cours...' : 'Generer le bilan IA' }}
            </button>
          }
        </section>
      </div>
    } @else if (!erreur()) {
      <p class="chargement">Chargement...</p>
    }
  `,
  styles: `
    .mois { min-width: 9rem; text-align: center; text-transform: capitalize; }
    .chiffre p { margin: 0; } .chiffre .montant { font-size: 1.4rem; margin: 0.2rem 0; }
    .hausse { color: var(--danger); } .baisse { color: var(--accent); }
    .bas { margin-top: 1rem; align-items: start; }
    .barres { list-style: none; padding: 0; margin: 0.5rem 0 0; display: flex; flex-direction: column; gap: 0.7rem; }
    .part { width: 3rem; text-align: right; }
    .piste { height: 8px; background: var(--fond); border-radius: 4px; margin-top: 0.25rem; overflow: hidden; }
    .barre { height: 100%; background: linear-gradient(90deg, var(--marine-clair), var(--ia)); border-radius: 4px; }
    .ia { border-top: 3px solid var(--ia); }
    .conseil { background: var(--ia-clair); border-radius: 8px; padding: 0.6rem 0.8rem; margin-bottom: 0.5rem; p { margin: 0.2rem 0 0; } }
  `,
})
export class Analyse implements OnInit {
  private readonly api = inject(ApiService);

  readonly moisMax = moisCourant();
  readonly mois = signal(moisCourant());
  readonly bilan = signal<BilanMensuel | null>(null);
  readonly iaEnCours = signal(false);
  readonly erreur = signal<string | null>(null);

  readonly evolution = computed(() => {
    const b = this.bilan();
    if (!b || b.moisPrecedent.depenses === 0) {
      return null;
    }
    return ((b.statistiques.depenses - b.moisPrecedent.depenses) / b.moisPrecedent.depenses) * 100;
  });

  readonly tnd = tnd;
  readonly nomMois = nomMois;

  ngOnInit(): void {
    this.charger(false);
  }

  changerMois(delta: number): void {
    this.mois.update((m) => decalerMois(m, delta));
    this.charger(false);
  }

  genererBilan(): void {
    this.charger(true);
  }

  private charger(avecIa: boolean): void {
    this.erreur.set(null);
    if (avecIa) {
      this.iaEnCours.set(true);
    } else {
      this.bilan.set(null);
    }
    this.api.bilanMensuel(this.mois(), avecIa).subscribe({
      next: (b) => {
        this.bilan.set(b);
        this.iaEnCours.set(false);
      },
      error: (e) => {
        this.erreur.set(messageErreur(e));
        this.iaEnCours.set(false);
      },
    });
  }
}
