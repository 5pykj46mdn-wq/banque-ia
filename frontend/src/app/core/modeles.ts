// Types echanges avec l'API Spring Boot (memes noms que les DTO Java).

export type Role = 'CLIENT' | 'ADMIN';

export interface Utilisateur {
  id: number;
  nom: string;
  prenom: string;
  email: string;
  role: Role;
}

export interface ConnexionReponse {
  jeton: string;
  expireDansSecondes: number;
  utilisateur: Utilisateur;
}

export interface Compte {
  id: number;
  numero: string;
  libelle: string;
  type: 'COURANT' | 'EPARGNE';
  solde: number;
  statut: 'ACTIF' | 'BLOQUE' | 'CLOTURE';
}

export type CodeCategorie =
  | 'ALIMENTATION' | 'RESTAURANTS' | 'TRANSPORT' | 'LOGEMENT' | 'FACTURES' | 'TELECOM' | 'SANTE'
  | 'EDUCATION' | 'LOISIRS' | 'SHOPPING' | 'ABONNEMENTS' | 'SALAIRE' | 'VIREMENT' | 'EPARGNE'
  | 'RETRAIT' | 'AUTRE';

export interface Categorie {
  code: CodeCategorie;
  libelle: string;
}

export type SourceCategorie = 'IA' | 'REGLES' | 'MANUELLE';

export interface Operation {
  id: number;
  compteId: number;
  compteLibelle: string;
  date: string;
  libelle: string;
  montant: number;
  categorie?: CodeCategorie;
  categorieLibelle?: string;
  source?: SourceCategorie;
  confiance?: number;
  justification?: string;
}

export interface NouvelleOperation {
  compteId: number;
  libelle: string;
  montant: number;
  debit: boolean;
  date?: string;
}

export interface ResultatCreation {
  transaction: Operation;
  messageIa: string;
}

export interface BilanCategorisation {
  total: number;
  classeesParIa: number;
  classeesParRegles: number;
  message: string;
}

export interface DepenseCategorie {
  categorie: CodeCategorie;
  libelle: string;
  montant: number;
  part: number;
}

export interface Statistiques {
  mois: string;
  revenus: number;
  depenses: number;
  solde: number;
  parCategorie: DepenseCategorie[];
  nbOperations: number;
  nbNonClassees: number;
}

export interface TexteIa {
  resume: string;
  pointsCles: string[];
  conseils: { titre: string; detail: string }[];
  alerte?: string;
}

export interface BilanMensuel {
  statistiques: Statistiques;
  moisPrecedent: Statistiques;
  analyseIa?: TexteIa;
  iaDisponible: boolean;
  messageIa?: string;
}

export interface MessageChat {
  role: 'client' | 'assistant';
  texte: string;
}

export interface ReponseAssistant {
  reponse: string;
  intention: string;
  suggestions: string[];
}

export interface StatutIa {
  disponible: boolean;
  modele: string;
}

export interface AppelIa {
  id: number;
  dateAppel: string;
  fonctionnalite: string;
  modele: string;
  versionPrompt: string;
  dureeMs: number;
  statut: 'SUCCES' | 'ERREUR' | 'REPONSE_INVALIDE';
  typeErreur?: string;
}

export interface ErreurApi {
  statut: number;
  code: string;
  message: string;
}
