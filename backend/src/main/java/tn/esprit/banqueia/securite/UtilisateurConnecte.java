package tn.esprit.banqueia.securite;

import tn.esprit.banqueia.utilisateur.Role;

/** Utilisateur authentifie, extrait du jeton JWT a chaque requete. */
public record UtilisateurConnecte(Long id, String email, Role role) {
}
