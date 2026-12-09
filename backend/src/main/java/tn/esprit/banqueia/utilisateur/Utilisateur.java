package tn.esprit.banqueia.utilisateur;

import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "utilisateurs")
public class Utilisateur {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String nom;

    @Column(nullable = false)
    private String prenom;

    @Column(nullable = false, unique = true)
    private String email;

    /** Mot de passe hache avec BCrypt, jamais en clair. */
    @Column(nullable = false)
    private String motDePasse;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role role = Role.CLIENT;

    private int nbEchecs;

    private LocalDateTime bloqueJusqua;

    protected Utilisateur() {
    }

    public Utilisateur(String nom, String prenom, String email, String motDePasse, Role role) {
        this.nom = nom;
        this.prenom = prenom;
        this.email = email;
        this.motDePasse = motDePasse;
        this.role = role;
    }

    public boolean estBloque(LocalDateTime maintenant) {
        return bloqueJusqua != null && bloqueJusqua.isAfter(maintenant);
    }

    public void enregistrerEchec() {
        nbEchecs++;
    }

    public void bloquerJusqua(LocalDateTime fin) {
        this.bloqueJusqua = fin;
    }

    public void reinitialiserEchecs() {
        nbEchecs = 0;
        bloqueJusqua = null;
    }

    public Long getId() { return id; }
    public String getNom() { return nom; }
    public String getPrenom() { return prenom; }
    public String getEmail() { return email; }
    public String getMotDePasse() { return motDePasse; }
    public Role getRole() { return role; }
    public int getNbEchecs() { return nbEchecs; }
    public LocalDateTime getBloqueJusqua() { return bloqueJusqua; }
}
