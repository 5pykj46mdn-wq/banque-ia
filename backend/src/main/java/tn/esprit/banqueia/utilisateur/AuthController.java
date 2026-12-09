package tn.esprit.banqueia.utilisateur;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import tn.esprit.banqueia.securite.UtilisateurConnecte;
import tn.esprit.banqueia.commun.ApiException;
import tn.esprit.banqueia.utilisateur.AuthDtos.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final UtilisateurRepository utilisateurs;

    public AuthController(AuthService authService, UtilisateurRepository utilisateurs) {
        this.authService = authService;
        this.utilisateurs = utilisateurs;
    }

    @PostMapping("/connexion")
    public ConnexionReponse connexion(@Valid @RequestBody ConnexionRequete requete) {
        return authService.connecter(requete);
    }

    @PostMapping("/inscription")
    @ResponseStatus(HttpStatus.CREATED)
    public UtilisateurDto inscription(@Valid @RequestBody InscriptionRequete requete) {
        return authService.inscrire(requete);
    }

    @GetMapping("/moi")
    public UtilisateurDto moi(@AuthenticationPrincipal UtilisateurConnecte moi) {
        return utilisateurs.findById(moi.id())
                .map(UtilisateurDto::de)
                .orElseThrow(() -> ApiException.introuvable("Utilisateur"));
    }
}
