import { HttpClient, HttpErrorResponse, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import {
  AppelIa, BilanCategorisation, BilanMensuel, Categorie, CodeCategorie, Compte, ErreurApi, MessageChat,
  NouvelleOperation, Operation, ReponseAssistant, ResultatCreation, StatutIa,
} from './modeles';

/** Tous les appels a l'API REST du back-end. */
@Injectable({ providedIn: 'root' })
export class ApiService {
  private readonly http = inject(HttpClient);

  comptes(): Observable<Compte[]> {
    return this.http.get<Compte[]>('/api/comptes');
  }

  operations(filtres: { compteId?: number; mois?: string; categorie?: CodeCategorie } = {}): Observable<Operation[]> {
    let params = new HttpParams();
    Object.entries(filtres).forEach(([cle, valeur]) => {
      if (valeur !== undefined && valeur !== null && valeur !== '') {
        params = params.set(cle, String(valeur));
      }
    });
    return this.http.get<Operation[]>('/api/transactions', { params });
  }

  categories(): Observable<Categorie[]> {
    return this.http.get<Categorie[]>('/api/transactions/categories');
  }

  creerOperation(op: NouvelleOperation): Observable<ResultatCreation> {
    return this.http.post<ResultatCreation>('/api/transactions', op);
  }

  categoriserNonClassees(): Observable<BilanCategorisation> {
    return this.http.post<BilanCategorisation>('/api/transactions/categoriser', {});
  }

  corrigerCategorie(id: number, categorie: CodeCategorie): Observable<Operation> {
    return this.http.patch<Operation>(`/api/transactions/${id}/categorie`, { categorie });
  }

  bilanMensuel(mois: string, avecIa: boolean): Observable<BilanMensuel> {
    return this.http.get<BilanMensuel>('/api/analyse/mensuelle', { params: { mois, ia: avecIa } });
  }

  envoyerMessage(message: string, historique: MessageChat[]): Observable<ReponseAssistant> {
    return this.http.post<ReponseAssistant>('/api/assistant/message', { message, historique });
  }

  statutIa(): Observable<StatutIa> {
    return this.http.get<StatutIa>('/api/ia/statut');
  }

  journalIa(): Observable<AppelIa[]> {
    return this.http.get<AppelIa[]>('/api/ia/journal');
  }
}

/** Message lisible a partir d'une erreur HTTP (le back-end renvoie toujours { code, message }). */
export function messageErreur(e: unknown): string {
  if (e instanceof HttpErrorResponse) {
    const corps = e.error as Partial<ErreurApi> | null;
    if (corps?.message) {
      return corps.message;
    }
    if (e.status === 0) {
      return 'Le serveur est injoignable. Verifiez que le back-end est demarre.';
    }
  }
  return 'Une erreur est survenue.';
}
