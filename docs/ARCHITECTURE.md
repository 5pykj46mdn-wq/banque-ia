# Architecture

## Vue d'ensemble

```mermaid
flowchart LR
    U[Client<br/>navigateur] -->|HTTPS| F[Front-end Angular 22<br/>SPA]
    F -->|REST JSON + JWT| B[Back-end Spring Boot 3.5]
    B -->|JPA| D[(PostgreSQL 17)]
    B -->|HTTPS, donnees anonymisees| G[API Google Gemini<br/>gemini-3.5-flash-lite]
```

- **Front-end** : Angular 22, composants standalone, *signals*, routage avec chargement à la demande, intercepteur HTTP qui ajoute le jeton JWT.
- **Back-end** : architecture en couches par module (contrôleur REST → service → repository), sécurité Spring Security sans état (JWT de 15 min, blocage après 5 échecs de connexion).
- **IA** : un seul point d'entrée, `ServiceIa`, utilisé par les deux modules.

## Couche IA (back-end, package `ia`)

```mermaid
flowchart TB
    M[Module : categorisation, analyse, assistant] --> A[Anonymiseur<br/>noms, e-mails, IBAN, cartes, telephones, codes PIN et mots de passe]
    A --> S[ServiceIa]
    P[CataloguePrompts<br/>resources/prompts/*.txt versionnes] --> S
    S --> L{{LlmClient<br/>interface}}
    L --> G[GeminiClient<br/>timeout, quota, cle absente, 1 nouvelle tentative]
    G --> S
    S --> V[ValidateurReponseIa<br/>JSON vers record Java + Bean Validation]
    V -->|invalide| R[1 nouvelle tentative<br/>avec rappel du format]
    V -->|valide| M
    S --> J[(Journal appels_ia<br/>sans contenu)]
```

| Composant | Rôle | Exigence du sujet |
|---|---|---|
| `Anonymiseur` | Masque les données personnelles avant l'envoi | Pas de données personnelles brutes |
| `CataloguePrompts` | Prompts système dans des fichiers versionnés (`# version: x.y`) | Présentation des prompts |
| `LlmClient` / `GeminiClient` | Appel HTTP, délai max 20 s, erreurs typées (`IaException`) | Gestion timeout, quota, clé absente |
| `ValidateurReponseIa` | Refuse un JSON mal formé, un champ inconnu, une catégorie inventée, une valeur hors bornes | Sortie validée avant affichage |
| `ServiceIa` | Orchestration, nouvelle tentative si la sortie est invalide, journalisation | Suivi et maintenance |
| `ClassificateurRegles` | Classement par mots-clés si l'IA est indisponible | Robustesse |

## Module 1 — Opérations intelligentes

```mermaid
sequenceDiagram
    actor C as Client
    participant UI as Angular
    participant API as TransactionController
    participant CS as CategorisationService
    participant IA as ServiceIa / Gemini
    C->>UI: Classer avec l'IA
    UI->>API: POST /api/transactions/categoriser
    API->>CS: categoriser(operations non classees)
    CS->>CS: anonymiser les libelles (lots de 25)
    CS->>IA: prompt "categorisation" v1.2 + liste JSON
    alt reponse valide
        IA-->>CS: {resultats: [index, categorie, confiance, justification]}
        CS->>CS: controle des index (connus, uniques)
    else erreur (quota, delai, cle absente) ou sortie invalide
        IA-->>CS: IaException
        CS->>CS: regles de secours
    end
    CS-->>API: bilan (nb IA, nb regles, message)
    API-->>UI: 200 OK
```

**Bilan mensuel** : le back-end calcule tous les montants (revenus, dépenses, répartition par catégorie, mois précédent). Le LLM ne reçoit que ces totaux et rédige uniquement le texte : il ne peut pas inventer un chiffre affiché à l'écran.

## Module 2 — Assistant bancaire

Approche « RAG simple » : à chaque question, le back-end construit un **contexte client anonymisé** (types de comptes et soldes, dépenses du mois par catégorie, 5 dernières opérations sans numéros ni noms) et y ajoute la **FAQ de la banque**. Le modèle répond uniquement à partir de ces deux sources.

Protections :
- question et historique anonymisés, historique limité à 6 messages, question limitée à 500 caractères ;
- message du client placé entre `<<<` et `>>>`, avec consigne d'ignorer toute instruction qu'il contient (injection de prompt) ;
- l'assistant ne peut exécuter aucune opération et ne demande jamais de mot de passe ;
- sortie validée (`intention` dans une liste fermée, longueurs bornées) puis numéros de carte et IBAN masqués une seconde fois.

## API REST

| Méthode | Route | Description |
|---|---|---|
| POST | `/api/auth/connexion` | Connexion, renvoie un JWT |
| POST | `/api/auth/inscription` | Création de compte client |
| GET | `/api/comptes` | Comptes du client |
| GET | `/api/transactions?mois=AAAA-MM&compteId=&categorie=` | Opérations |
| POST | `/api/transactions` | Nouvelle opération, classée aussitôt |
| POST | `/api/transactions/categoriser` | Classe les opérations non classées |
| PATCH | `/api/transactions/{id}/categorie` | Correction manuelle |
| GET | `/api/analyse/mensuelle?mois=AAAA-MM&ia=true` | Statistiques + bilan IA |
| POST | `/api/assistant/message` | Question à l'assistant |
| GET | `/api/ia/statut` | IA configurée ou non |
| GET | `/api/ia/journal` | 20 derniers appels IA |

## Tests

| Test | Ce qu'il vérifie |
|---|---|
| `AnonymiseurTest` | Noms, e-mails, IBAN, cartes, téléphones, codes PIN et mots de passe masqués ; montants et simples questions conservés |
| `ValidateurReponseIaTest` | Catégorie inventée, confiance hors bornes, champ inconnu, texte libre refusés |
| `GeminiClientTest` | Clé absente, quota (429), panne avec nouvelle tentative, réponse bloquée |
| `CategorisationServiceTest` | Chaîne complète avec un faux LLM : rien de personnel n'est envoyé, repli sur les règles |
| `ClassificateurReglesTest` | Règles de secours |
| `AuthServiceTest` | Blocage après 5 échecs pendant 15 min |
| `ApplicationIntegrationTest` | Bout en bout avec H2 : sécurité des routes, consultation, comportement sans clé IA |
| Front : `format.spec`, `api.service.spec` | Formatage TND, messages d'erreur |

## Déploiement

- `docker-compose.yml` : PostgreSQL + back-end + front-end (Nginx qui relaie `/api`).
- `.github/workflows/ci.yml` : à chaque push, tests et build du back-end (Maven) et du front-end (Angular).
- Secrets (`GEMINI_API_KEY`, `JWT_SECRET`) uniquement par variables d'environnement, jamais dans Git (`.env` est ignoré).
