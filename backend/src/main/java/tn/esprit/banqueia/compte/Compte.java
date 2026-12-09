package tn.esprit.banqueia.compte;

import jakarta.persistence.*;
import tn.esprit.banqueia.utilisateur.Utilisateur;

import java.math.BigDecimal;

@Entity
@Table(name = "comptes")
public class Compte {

    public enum Type { COURANT, EPARGNE }

    public enum Statut { ACTIF, BLOQUE, CLOTURE }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String numero;

    @Column(nullable = false)
    private String libelle;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Type type;

    @Column(nullable = false, precision = 15, scale = 3)
    private BigDecimal solde = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Statut statut = Statut.ACTIF;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    private Utilisateur proprietaire;

    protected Compte() {
    }

    public Compte(String numero, String libelle, Type type, BigDecimal solde, Utilisateur proprietaire) {
        this.numero = numero;
        this.libelle = libelle;
        this.type = type;
        this.solde = solde;
        this.proprietaire = proprietaire;
    }

    /** Applique un mouvement : montant negatif = debit, positif = credit. */
    public void appliquerMouvement(BigDecimal montant) {
        if (statut != Statut.ACTIF) {
            throw new IllegalStateException("Le compte " + numero + " n'est pas actif");
        }
        this.solde = this.solde.add(montant);
    }

    public Long getId() { return id; }
    public String getNumero() { return numero; }
    public String getLibelle() { return libelle; }
    public Type getType() { return type; }
    public BigDecimal getSolde() { return solde; }
    public Statut getStatut() { return statut; }
    public Utilisateur getProprietaire() { return proprietaire; }
}
