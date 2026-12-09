import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ApiService, messageErreur } from '../../core/api.service';
import { decalerMois, moisCourant, nomMois, tnd } from '../../core/format';
import { Categorie, CodeCategorie, Compte, Operation } from '../../core/modeles';

/** Module 1 - Operations et categorisation intelligente. */
@Component({
  selector: 'app-transactions',
  imports: [FormsModule, DatePipe, DecimalPipe],
  template: `
    <div class="page-entete">
      <div>
        <h1>Operations</h1>
        <p>Chaque operation est classee automatiquement par l'IA. Vous pouvez corriger une categorie.</p>
      </div>
      <button class="btn btn-ia" type="button" (click)="categoriser()" [disabled]="classementEnCours() || nbNonClassees() === 0">
        @if (classementEnCours()) { Classement par l'IA... } @else { Classer avec l'IA ({{ nbNonClassees() }}) }
      </button>
    </div>

    @if (info()) {
      <div class="message message-succes" role="status">{{ info() }}</div>
    }
    @if (erreur()) {
      <div class="message message-erreur" role="alert">{{ erreur() }}</div>
    }

    <div class="grille-ops">
      <section class="carte">
        <div class="ligne filtres">
          <button class="btn btn-lien" type="button" (click)="changerMois(-1)" aria-label="Mois precedent">&#8249;</button>
          <strong class="mois">{{ nomMois(mois()) }}</strong>
          <button class="btn btn-lien" type="button" (click)="changerMois(1)" aria-label="Mois suivant">&#8250;</button>
          <span class="espace"></span>
          <select aria-label="Filtrer par categorie" [ngModel]="filtreCategorie()" (ngModelChange)="filtreCategorie.set($event)">
            <option value="">Toutes les categories</option>
            @for (c of categories(); track c.code) {
              <option [value]="c.code">{{ c.libelle }}</option>
            }
          </select>
        </div>

        @if (chargement()) {
          <p class="chargement">Chargement...</p>
        } @else {
          <table>
            <thead>
              <tr>
                <th>Date</th>
                <th>Libelle</th>
                <th>Categorie</th>
                <th class="cellule-droite">Montant</th>
              </tr>
            </thead>
            <tbody>
              @for (o of operationsFiltrees(); track o.id) {
                <tr>
                  <td class="doux petit">{{ o.date | date: 'dd/MM/yyyy' }}</td>
                  <td>
                    {{ o.libelle }}
                    @if (o.justification) {
                      <div class="petit doux">IA : {{ o.justification }}</div>
                    }
                  </td>
                  <td>
                    <div class="categorie">
                      <select [attr.aria-label]="'Categorie de ' + o.libelle"
                              [ngModel]="o.categorie ?? ''" (ngModelChange)="corriger(o, $event)">
                        <option value="" disabled>Non classee</option>
                        @for (c of categories(); track c.code) {
                          <option [value]="c.code">{{ c.libelle }}</option>
                        }
                      </select>
                      @switch (o.source) {
                        @case ('IA') {
                          <span class="pastille pastille-ia" [title]="'Confiance du modele : ' + ((o.confiance ?? 0) * 100 | number: '1.0-0') + ' %'">
                            IA {{ (o.confiance ?? 0) * 100 | number: '1.0-0' }}%
                          </span>
                        }
                        @case ('REGLES') { <span class="pastille pastille-regles" title="Classee par les regles de secours">Regles</span> }
                        @case ('MANUELLE') { <span class="pastille pastille-manuelle">Vous</span> }
                      }
                    </div>
                  </td>
                  <td class="cellule-droite montant" [class.credit]="o.montant > 0">{{ tnd(o.montant) }}</td>
                </tr>
              } @empty {
                <tr><td colspan="4" class="doux">Aucune operation pour cette periode.</td></tr>
              }
            </tbody>
          </table>
        }
      </section>

      <aside class="carte nouvelle">
        <h2>Nouvelle operation</h2>
        <p class="doux petit">Saisissez une depense : l'IA la classe des l'enregistrement.</p>
        <form (ngSubmit)="ajouter()">
          <div class="champ">
            <label for="compte">Compte</label>
            <select id="compte" name="compte" [ngModel]="compteId()" (ngModelChange)="compteId.set(+$event)">
              @for (c of comptes(); track c.id) {
                <option [value]="c.id">{{ c.libelle }}</option>
              }
            </select>
          </div>
          <div class="champ">
            <label for="libelle">Libelle</label>
            <input id="libelle" name="libelle" maxlength="120" placeholder="ex. CB MONOPRIX LAC 2"
                   [ngModel]="libelle()" (ngModelChange)="libelle.set($event)" />
          </div>
          <div class="ligne">
            <div class="champ espace">
              <label for="montant">Montant (TND)</label>
              <input id="montant" name="montant" type="number" min="0.001" step="0.001"
                     [ngModel]="montant()" (ngModelChange)="montant.set($event)" />
            </div>
            <div class="champ espace">
              <label for="sens">Sens</label>
              <select id="sens" name="sens" [ngModel]="debit()" (ngModelChange)="debit.set($event)">
                <option [ngValue]="true">Depense</option>
                <option [ngValue]="false">Revenu</option>
              </select>
            </div>
          </div>
          <button class="btn" type="submit" [disabled]="ajoutEnCours() || !libelle().trim() || !(montant() > 0)">
            {{ ajoutEnCours() ? 'Enregistrement...' : 'Enregistrer' }}
          </button>
        </form>
      </aside>
    </div>
  `,
  styles: `
    .grille-ops { display: grid; grid-template-columns: minmax(0, 1fr) 300px; gap: 1rem; align-items: start; }
    .filtres { margin-bottom: 0.75rem; select { width: auto; } }
    .mois { min-width: 9rem; text-align: center; text-transform: capitalize; }
    .categorie { display: flex; align-items: center; gap: 0.4rem; select { width: auto; padding: 0.3rem 0.4rem; } }
    .nouvelle { position: sticky; top: 1rem; }
    @media (max-width: 1000px) { .grille-ops { grid-template-columns: 1fr; } .nouvelle { position: static; } }
  `,
})
export class Transactions implements OnInit {
  private readonly api = inject(ApiService);

  readonly mois = signal(moisCourant());
  readonly operations = signal<Operation[]>([]);
  readonly categories = signal<Categorie[]>([]);
  readonly comptes = signal<Compte[]>([]);
  readonly filtreCategorie = signal<CodeCategorie | ''>('');
  readonly chargement = signal(true);
  readonly classementEnCours = signal(false);
  readonly info = signal<string | null>(null);
  readonly erreur = signal<string | null>(null);

  // Formulaire
  readonly compteId = signal<number | null>(null);
  readonly libelle = signal('');
  readonly montant = signal<number>(0);
  readonly debit = signal(true);
  readonly ajoutEnCours = signal(false);

  readonly operationsFiltrees = computed(() => {
    const filtre = this.filtreCategorie();
    return filtre ? this.operations().filter((o) => o.categorie === filtre) : this.operations();
  });
  readonly nbNonClassees = computed(() => this.operations().filter((o) => !o.categorie).length);

  readonly tnd = tnd;
  readonly nomMois = nomMois;

  ngOnInit(): void {
    this.api.categories().subscribe((c) => this.categories.set(c));
    this.api.comptes().subscribe((c) => {
      this.comptes.set(c);
      this.compteId.set(c[0]?.id ?? null);
    });
    this.charger();
  }

  changerMois(delta: number): void {
    this.mois.update((m) => decalerMois(m, delta));
    this.charger();
  }

  charger(): void {
    this.chargement.set(true);
    this.api.operations({ mois: this.mois() }).subscribe({
      next: (ops) => {
        this.operations.set(ops);
        this.chargement.set(false);
      },
      error: (e) => {
        this.erreur.set(messageErreur(e));
        this.chargement.set(false);
      },
    });
  }

  categoriser(): void {
    this.classementEnCours.set(true);
    this.info.set(null);
    this.erreur.set(null);
    this.api.categoriserNonClassees().subscribe({
      next: (bilan) => {
        this.info.set(bilan.message);
        this.classementEnCours.set(false);
        this.charger();
      },
      error: (e) => {
        this.erreur.set(messageErreur(e));
        this.classementEnCours.set(false);
      },
    });
  }

  corriger(o: Operation, categorie: CodeCategorie): void {
    this.api.corrigerCategorie(o.id, categorie).subscribe({
      next: (maj) => this.operations.update((liste) => liste.map((x) => (x.id === maj.id ? maj : x))),
      error: (e) => this.erreur.set(messageErreur(e)),
    });
  }

  ajouter(): void {
    const compteId = this.compteId();
    if (compteId === null) {
      return;
    }
    this.ajoutEnCours.set(true);
    this.info.set(null);
    this.erreur.set(null);
    this.api
      .creerOperation({ compteId, libelle: this.libelle().trim(), montant: Number(this.montant()), debit: this.debit() })
      .subscribe({
        next: (r) => {
          this.info.set(`Operation enregistree, classee en "${r.transaction.categorieLibelle}". ${r.messageIa}`);
          this.libelle.set('');
          this.montant.set(0);
          this.ajoutEnCours.set(false);
          this.mois.set(moisCourant());
          this.charger();
        },
        error: (e) => {
          this.erreur.set(messageErreur(e));
          this.ajoutEnCours.set(false);
        },
      });
  }
}
