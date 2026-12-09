package tn.esprit.banqueia.utilisateur;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.banqueia.commun.ApiException;
import tn.esprit.banqueia.config.AppProperties;
import tn.esprit.banqueia.securite.JwtService;
import tn.esprit.banqueia.utilisateur.AuthDtos.ConnexionReponse;
import tn.esprit.banqueia.utilisateur.AuthDtos.ConnexionRequete;
import tn.esprit.banqueia.utilisateur.AuthDtos.InscriptionRequete;
import tn.esprit.banqueia.utilisateur.AuthDtos.UtilisateurDto;

import java.time.Clock;
import java.time.LocalDateTime;

/**
 * Authentification avec blocage temporaire apres N echecs (exigence de securite du dossier de conception).
 */
@Service
public class AuthService {

    private final UtilisateurRepository utilisateurs;
    private final PasswordEncoder encodeur;
    private final JwtService jwt;
    private final AppProperties props;
    private final Clock horloge;

    public AuthService(UtilisateurRepository utilisateurs, PasswordEncoder encodeur, JwtService jwt,
                       AppProperties props, Clock horloge) {
        this.utilisateurs = utilisateurs;
        this.encodeur = encodeur;
        this.jwt = jwt;
        this.props = props;
        this.horloge = horloge;
    }

    /*
     * noRollbackFor : le compteur d'echecs doit etre enregistre meme quand on renvoie une erreur 401.
     */
    @Transactional(noRollbackFor = ApiException.class)
    public ConnexionReponse connecter(ConnexionRequete requete) {
        LocalDateTime maintenant = LocalDateTime.now(horloge);
        Utilisateur u = utilisateurs.findByEmailIgnoreCase(requete.email())
                .orElseThrow(AuthService::identifiantsInvalides);

        if (u.estBloque(maintenant)) {
            throw new ApiException(HttpStatus.LOCKED, "COMPTE_BLOQUE",
                    "Compte bloque temporairement apres trop d'echecs. Reessayez plus tard.");
        }

        if (!encodeur.matches(requete.motDePasse(), u.getMotDePasse())) {
            u.enregistrerEchec();
            if (u.getNbEchecs() >= props.securite().maxEchecsConnexion()) {
                u.bloquerJusqua(maintenant.plusMinutes(props.securite().dureeBlocageMinutes()));
            }
            utilisateurs.save(u);
            throw identifiantsInvalides();
        }

        u.reinitialiserEchecs();
        utilisateurs.save(u);
        return new ConnexionReponse(jwt.genererJeton(u), props.jwt().expirationMinutes() * 60L, UtilisateurDto.de(u));
    }

    @Transactional
    public UtilisateurDto inscrire(InscriptionRequete requete) {
        if (utilisateurs.existsByEmailIgnoreCase(requete.email())) {
            throw new ApiException(HttpStatus.CONFLICT, "EMAIL_UTILISE", "Cet e-mail est deja utilise");
        }
        Utilisateur u = new Utilisateur(requete.nom(), requete.prenom(), requete.email().toLowerCase(),
                encodeur.encode(requete.motDePasse()), Role.CLIENT);
        return UtilisateurDto.de(utilisateurs.save(u));
    }

    private static ApiException identifiantsInvalides() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "IDENTIFIANTS_INVALIDES", "E-mail ou mot de passe incorrect");
    }
}
