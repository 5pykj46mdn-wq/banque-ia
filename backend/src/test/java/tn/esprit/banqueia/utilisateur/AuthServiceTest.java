package tn.esprit.banqueia.utilisateur;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import tn.esprit.banqueia.commun.ApiException;
import tn.esprit.banqueia.config.AppProperties;
import tn.esprit.banqueia.securite.JwtService;
import tn.esprit.banqueia.utilisateur.AuthDtos.ConnexionRequete;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AuthServiceTest {

    private static final AppProperties PROPS = new AppProperties(
            new AppProperties.Jwt("une-cle-de-test-suffisamment-longue-123456", 15),
            new AppProperties.Securite(5, 15),
            new AppProperties.Cors(List.of()),
            false,
            new AppProperties.Ia("", "m", "http://x", 5, 0.2));

    private final UtilisateurRepository repo = mock(UtilisateurRepository.class);
    private final BCryptPasswordEncoder encodeur = new BCryptPasswordEncoder(4);
    private final Clock horloge = Clock.fixed(Instant.parse("2026-12-08T10:00:00Z"), ZoneOffset.UTC);
    private final AuthService service = new AuthService(repo, encodeur, new JwtService(PROPS), PROPS, horloge);
    private Utilisateur amira;

    @BeforeEach
    void preparer() {
        amira = new Utilisateur("Ben Salah", "Amira", "amira@test.tn", encodeur.encode("BonMotDePasse1"), Role.CLIENT);
        when(repo.findByEmailIgnoreCase("amira@test.tn")).thenReturn(Optional.of(amira));
        when(repo.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    @Test
    void connexionReussieRenvoieUnJeton() {
        var reponse = service.connecter(new ConnexionRequete("amira@test.tn", "BonMotDePasse1"));
        assertThat(reponse.jeton()).isNotBlank();
        assertThat(reponse.expireDansSecondes()).isEqualTo(900);
    }

    @Test
    void compteBloqueApresCinqEchecs() {
        for (int i = 0; i < 5; i++) {
            assertThatThrownBy(() -> service.connecter(new ConnexionRequete("amira@test.tn", "faux")))
                    .isInstanceOfSatisfying(ApiException.class,
                            e -> assertThat(e.getStatut()).isEqualTo(HttpStatus.UNAUTHORIZED));
        }
        // Meme avec le bon mot de passe, le compte est bloque pendant 15 minutes.
        assertThatThrownBy(() -> service.connecter(new ConnexionRequete("amira@test.tn", "BonMotDePasse1")))
                .isInstanceOfSatisfying(ApiException.class,
                        e -> assertThat(e.getStatut()).isEqualTo(HttpStatus.LOCKED));
        assertThat(amira.getBloqueJusqua()).isEqualTo(java.time.LocalDateTime.parse("2026-12-08T10:15:00"));
    }

    @Test
    void unSuccesRemetLeCompteurAZero() {
        assertThatThrownBy(() -> service.connecter(new ConnexionRequete("amira@test.tn", "faux")));
        service.connecter(new ConnexionRequete("amira@test.tn", "BonMotDePasse1"));
        assertThat(amira.getNbEchecs()).isZero();
    }
}
