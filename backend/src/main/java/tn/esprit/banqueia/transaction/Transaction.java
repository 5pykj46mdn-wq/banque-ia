package tn.esprit.banqueia.transaction;

import jakarta.persistence.*;
import tn.esprit.banqueia.compte.Compte;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "transactions")
public class Transaction {

    /** Origine de la categorie : utile pour expliquer a l'utilisateur et mesurer la qualite de l'IA. */
    public enum SourceCategorie { IA, REGLES, MANUELLE }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    private Compte compte;

    @Column(nullable = false)
    private LocalDate dateOperation;

    @Column(nullable = false)
    private String libelle;

    /** Negatif = debit (sortie), positif = credit (entree). En TND, 3 decimales. */
    @Column(nullable = false, precision = 15, scale = 3)
    private BigDecimal montant;

    @Enumerated(EnumType.STRING)
    private Categorie categorie;

    @Enumerated(EnumType.STRING)
    private SourceCategorie sourceCategorie;

    private Double confianceIa;

    private String justificationIa;

    protected Transaction() {
    }

    public Transaction(Compte compte, LocalDate dateOperation, String libelle, BigDecimal montant) {
        this.compte = compte;
        this.dateOperation = dateOperation;
        this.libelle = libelle;
        this.montant = montant;
    }

    public boolean estDebit() {
        return montant.signum() < 0;
    }

    public void classer(Categorie categorie, SourceCategorie source, Double confiance, String justification) {
        this.categorie = categorie;
        this.sourceCategorie = source;
        this.confianceIa = confiance;
        this.justificationIa = justification;
    }

    public Long getId() { return id; }
    public Compte getCompte() { return compte; }
    public LocalDate getDateOperation() { return dateOperation; }
    public String getLibelle() { return libelle; }
    public BigDecimal getMontant() { return montant; }
    public Categorie getCategorie() { return categorie; }
    public SourceCategorie getSourceCategorie() { return sourceCategorie; }
    public Double getConfianceIa() { return confianceIa; }
    public String getJustificationIa() { return justificationIa; }
}
