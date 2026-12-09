package tn.esprit.banqueia.transaction;

/** Liste fermee des categories : le LLM ne peut pas en inventer d'autres (verifie par la validation). */
public enum Categorie {
    ALIMENTATION("Alimentation"),
    RESTAURANTS("Restaurants et cafes"),
    TRANSPORT("Transport"),
    LOGEMENT("Logement"),
    FACTURES("Factures"),
    TELECOM("Telecom"),
    SANTE("Sante"),
    EDUCATION("Education"),
    LOISIRS("Loisirs"),
    SHOPPING("Shopping"),
    ABONNEMENTS("Abonnements"),
    SALAIRE("Salaire"),
    VIREMENT("Virement"),
    EPARGNE("Epargne"),
    RETRAIT("Retrait"),
    AUTRE("Autre");

    private final String libelle;

    Categorie(String libelle) {
        this.libelle = libelle;
    }

    public String getLibelle() {
        return libelle;
    }
}
