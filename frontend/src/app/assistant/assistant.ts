import { Component, ElementRef, inject, signal, viewChild } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ApiService, messageErreur } from '../core/api.service';
import { MessageChat } from '../core/modeles';

interface Bulle extends MessageChat {
  erreur?: boolean;
}

/** Module 2 - Assistant bancaire : widget de chat flottant, present sur toutes les pages. */
@Component({
  selector: 'app-assistant',
  imports: [FormsModule],
  template: `
    @if (ouvert()) {
      <section class="fenetre carte" role="dialog" aria-label="Assistant Banque IA">
        <header>
          <div>
            <strong>Assistant Banque IA</strong>
            <div class="petit sous-titre">Repond a partir de vos comptes et de la FAQ</div>
          </div>
          <button class="fermer" type="button" (click)="ouvert.set(false)" aria-label="Fermer l'assistant">&times;</button>
        </header>

        <div class="fil" #fil aria-live="polite">
          @for (m of messages(); track $index) {
            <div class="bulle" [class.client]="m.role === 'client'" [class.erreur]="m.erreur">{{ m.texte }}</div>
          }
          @if (enCours()) {
            <div class="bulle ecrit"><span></span><span></span><span></span></div>
          }
        </div>

        @if (suggestions().length && !enCours()) {
          <div class="suggestions">
            @for (s of suggestions(); track s) {
              <button type="button" (click)="envoyer(s)">{{ s }}</button>
            }
          </div>
        }

        <form (ngSubmit)="envoyer(saisie())">
          <input name="saisie" maxlength="500" placeholder="Posez votre question..." autocomplete="off"
                 [ngModel]="saisie()" (ngModelChange)="saisie.set($event)" [disabled]="enCours()" />
          <button class="btn btn-ia" type="submit" [disabled]="enCours() || !saisie().trim()">Envoyer</button>
        </form>
        <p class="avertissement">L'assistant ne peut pas faire d'operation et ne vous demandera jamais de mot de passe.</p>
      </section>
    }
    <button class="lanceur" type="button" (click)="ouvert.update((o) => !o)"
            aria-label="Assistant Banque IA" [attr.aria-expanded]="ouvert()">
      {{ ouvert() ? '×' : 'IA' }}
    </button>
  `,
  styles: `
    .lanceur {
      position: fixed; right: 24px; bottom: 24px; width: 58px; height: 58px; border-radius: 50%; border: none;
      background: var(--ia); color: #fff; font-weight: 800; font-size: 1.05rem; cursor: pointer; z-index: 20;
      box-shadow: 0 6px 20px rgba(107, 79, 216, 0.45);
    }
    .fenetre {
      position: fixed; right: 24px; bottom: 96px; width: min(380px, calc(100vw - 32px)); height: min(560px, calc(100vh - 130px));
      display: flex; flex-direction: column; padding: 0; overflow: hidden; z-index: 20;
    }
    header {
      display: flex; justify-content: space-between; align-items: center; padding: 0.8rem 1rem;
      background: var(--marine); color: #fff;
    }
    .sous-titre { color: #c9d3e6; }
    .fermer { background: none; border: none; color: #fff; font-size: 1.5rem; cursor: pointer; line-height: 1; }
    .fil { flex: 1; overflow-y: auto; padding: 1rem; display: flex; flex-direction: column; gap: 0.5rem; background: var(--fond); }
    .bulle {
      max-width: 85%; padding: 0.55rem 0.8rem; border-radius: 12px 12px 12px 4px; background: #fff;
      border: 1px solid var(--bord); white-space: pre-wrap; font-size: 0.92rem;
      &.client { align-self: flex-end; background: var(--marine); color: #fff; border-color: var(--marine); border-radius: 12px 12px 4px 12px; }
      &.erreur { background: var(--danger-clair); color: var(--danger); border-color: transparent; }
    }
    .ecrit span {
      display: inline-block; width: 6px; height: 6px; margin: 0 2px; border-radius: 50%; background: var(--ia);
      animation: rebond 1s infinite;
      &:nth-child(2) { animation-delay: 0.15s; } &:nth-child(3) { animation-delay: 0.3s; }
    }
    @keyframes rebond { 0%, 80%, 100% { opacity: 0.3; } 40% { opacity: 1; } }
    .suggestions { display: flex; flex-wrap: wrap; gap: 0.4rem; padding: 0.5rem 1rem 0; background: var(--fond);
      button { border: 1px solid var(--ia); color: var(--ia); background: #fff; border-radius: 999px; padding: 0.25rem 0.7rem;
        font: inherit; font-size: 0.8rem; cursor: pointer; } }
    form { display: flex; gap: 0.5rem; padding: 0.75rem 1rem 0.25rem; background: #fff; border-top: 1px solid var(--bord); }
    .avertissement { font-size: 0.72rem; color: var(--texte-doux); margin: 0; padding: 0 1rem 0.6rem; background: #fff; }
  `,
})
export class Assistant {
  private readonly api = inject(ApiService);
  private readonly fil = viewChild<ElementRef<HTMLDivElement>>('fil');

  readonly ouvert = signal(false);
  readonly saisie = signal('');
  readonly enCours = signal(false);
  readonly messages = signal<Bulle[]>([
    { role: 'assistant', texte: 'Bonjour ! Je peux vous renseigner sur vos soldes, vos depenses et les services de la banque.' },
  ]);
  readonly suggestions = signal<string[]>([
    'Quel est mon solde ?',
    'Combien ai-je depense en restaurants ce mois-ci ?',
    'Comment faire opposition sur ma carte ?',
  ]);

  envoyer(texte: string): void {
    const question = texte.trim();
    if (!question || this.enCours()) {
      return;
    }
    // Historique : les 6 derniers echanges valides, envoyes pour garder le fil de la conversation.
    const historique: MessageChat[] = this.messages()
      .filter((m) => !m.erreur)
      .slice(1)
      .slice(-6)
      .map(({ role, texte: t }) => ({ role, texte: t }));

    this.messages.update((l) => [...l, { role: 'client', texte: question }]);
    this.saisie.set('');
    this.suggestions.set([]);
    this.enCours.set(true);
    this.defiler();

    this.api.envoyerMessage(question, historique).subscribe({
      next: (r) => {
        this.messages.update((l) => [...l, { role: 'assistant', texte: r.reponse }]);
        this.suggestions.set(r.suggestions ?? []);
        this.enCours.set(false);
        this.defiler();
      },
      error: (e) => {
        this.messages.update((l) => [...l, { role: 'assistant', texte: messageErreur(e), erreur: true }]);
        this.enCours.set(false);
        this.defiler();
      },
    });
  }

  private defiler(): void {
    setTimeout(() => {
      const el = this.fil()?.nativeElement;
      if (el) {
        el.scrollTop = el.scrollHeight;
      }
    });
  }
}
