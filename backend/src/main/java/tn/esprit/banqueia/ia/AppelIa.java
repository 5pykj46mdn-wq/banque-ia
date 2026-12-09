package tn.esprit.banqueia.ia;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * Journal des appels au LLM : on garde la trace de chaque appel (sans le contenu, pour ne stocker
 * aucune donnee personnelle) afin de suivre la qualite, les erreurs et les temps de reponse.
 */
@Entity
@Table(name = "appels_ia")
public class AppelIa {

    public enum Statut { SUCCES, ERREUR, REPONSE_INVALIDE }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long utilisateurId;
    private LocalDateTime dateAppel;
    private String fonctionnalite;
    private String modele;
    private String versionPrompt;
    private long dureeMs;

    @Enumerated(EnumType.STRING)
    private Statut statut;

    private String typeErreur;

    protected AppelIa() {
    }

    public AppelIa(Long utilisateurId, String fonctionnalite, String modele, String versionPrompt,
                   long dureeMs, Statut statut, String typeErreur) {
        this.utilisateurId = utilisateurId;
        this.dateAppel = LocalDateTime.now();
        this.fonctionnalite = fonctionnalite;
        this.modele = modele;
        this.versionPrompt = versionPrompt;
        this.dureeMs = dureeMs;
        this.statut = statut;
        this.typeErreur = typeErreur;
    }

    public Long getId() { return id; }
    public Long getUtilisateurId() { return utilisateurId; }
    public LocalDateTime getDateAppel() { return dateAppel; }
    public String getFonctionnalite() { return fonctionnalite; }
    public String getModele() { return modele; }
    public String getVersionPrompt() { return versionPrompt; }
    public long getDureeMs() { return dureeMs; }
    public Statut getStatut() { return statut; }
    public String getTypeErreur() { return typeErreur; }
}
