package tn.esprit.banqueia.utilisateur;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Objets echanges avec le front-end pour l'authentification (DTO). */
public final class AuthDtos {

    private AuthDtos() {
    }

    public record ConnexionRequete(
            @NotBlank @Email String email,
            @NotBlank String motDePasse) { }

    public record InscriptionRequete(
            @NotBlank @Size(max = 60) String nom,
            @NotBlank @Size(max = 60) String prenom,
            @NotBlank @Email String email,
            @NotBlank @Size(min = 8, max = 100) String motDePasse) { }

    public record ConnexionReponse(
            String jeton,
            long expireDansSecondes,
            UtilisateurDto utilisateur) { }

    public record UtilisateurDto(Long id, String nom, String prenom, String email, Role role) {
        public static UtilisateurDto de(Utilisateur u) {
            return new UtilisateurDto(u.getId(), u.getNom(), u.getPrenom(), u.getEmail(), u.getRole());
        }
    }
}
