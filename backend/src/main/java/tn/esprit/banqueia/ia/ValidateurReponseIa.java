package tn.esprit.banqueia.ia;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.stream.Collectors;

/**
 * Valide la sortie du LLM AVANT de l'utiliser ou de l'afficher (regle du sujet : sortie validee).
 * <ol>
 *   <li>on isole le JSON (le modele ajoute parfois des balises ```json) ;</li>
 *   <li>on le convertit dans un record Java : un champ inconnu ou un mauvais type est refuse ;</li>
 *   <li>on applique les contraintes Bean Validation du record (@NotBlank, @Size, @DecimalMax...).</li>
 * </ol>
 */
@Component
public class ValidateurReponseIa {

    private final ObjectMapper json;
    private final Validator validateur;

    public ValidateurReponseIa(ObjectMapper json, Validator validateur) {
        this.json = json.copy().configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, true);
        this.validateur = validateur;
    }

    public <T> T valider(String brut, Class<T> type) {
        T objet;
        try {
            objet = json.readValue(extraireJson(brut), type);
        } catch (Exception e) {
            throw new IaException(IaException.Type.REPONSE_INVALIDE,
                    "JSON non conforme a " + type.getSimpleName() + " : " + e.getMessage(), e);
        }
        if (objet == null) {
            throw new IaException(IaException.Type.REPONSE_INVALIDE, "Reponse vide");
        }
        Set<ConstraintViolation<T>> erreurs = validateur.validate(objet);
        if (!erreurs.isEmpty()) {
            String detail = erreurs.stream()
                    .map(v -> v.getPropertyPath() + " " + v.getMessage())
                    .collect(Collectors.joining(", "));
            throw new IaException(IaException.Type.REPONSE_INVALIDE, "Contraintes non respectees : " + detail);
        }
        return objet;
    }

    /** Garde seulement le texte entre la premiere '{' et la derniere '}'. */
    static String extraireJson(String brut) {
        if (brut == null) {
            return "";
        }
        int debut = brut.indexOf('{');
        int fin = brut.lastIndexOf('}');
        if (debut < 0 || fin <= debut) {
            return brut.trim();
        }
        return brut.substring(debut, fin + 1);
    }
}
