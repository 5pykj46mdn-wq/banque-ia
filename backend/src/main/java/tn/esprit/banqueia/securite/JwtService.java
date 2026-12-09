package tn.esprit.banqueia.securite;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;
import tn.esprit.banqueia.config.AppProperties;
import tn.esprit.banqueia.utilisateur.Role;
import tn.esprit.banqueia.utilisateur.Utilisateur;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;

/** Creation et verification des jetons JWT (expiration : 15 minutes par defaut). */
@Service
public class JwtService {

    private final SecretKey cle;
    private final int expirationMinutes;

    public JwtService(AppProperties props) {
        byte[] octets = props.jwt().secret().getBytes(StandardCharsets.UTF_8);
        if (octets.length < 32) {
            throw new IllegalStateException("app.jwt.secret doit contenir au moins 32 caracteres");
        }
        this.cle = Keys.hmacShaKeyFor(octets);
        this.expirationMinutes = props.jwt().expirationMinutes();
    }

    public String genererJeton(Utilisateur u) {
        Instant maintenant = Instant.now();
        return Jwts.builder()
                .subject(String.valueOf(u.getId()))
                .claim("email", u.getEmail())
                .claim("role", u.getRole().name())
                .issuedAt(Date.from(maintenant))
                .expiration(Date.from(maintenant.plusSeconds(expirationMinutes * 60L)))
                .signWith(cle)
                .compact();
    }

    public Optional<UtilisateurConnecte> lire(String jeton) {
        try {
            Claims c = Jwts.parser().verifyWith(cle).build().parseSignedClaims(jeton).getPayload();
            return Optional.of(new UtilisateurConnecte(
                    Long.valueOf(c.getSubject()),
                    c.get("email", String.class),
                    Role.valueOf(c.get("role", String.class))));
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
