package tn.esprit.banqueia.commun;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import tn.esprit.banqueia.ia.IaException;

import java.time.Instant;
import java.util.stream.Collectors;

/** Transforme toutes les erreurs en une reponse JSON uniforme. */
@RestControllerAdvice
public class GestionnaireErreurs {

    private static final Logger log = LoggerFactory.getLogger(GestionnaireErreurs.class);

    public record ErreurApi(Instant date, int statut, String code, String message) {
        static ResponseEntity<ErreurApi> de(HttpStatus statut, String code, String message) {
            return ResponseEntity.status(statut).body(new ErreurApi(Instant.now(), statut.value(), code, message));
        }
    }

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ErreurApi> metier(ApiException e) {
        return ErreurApi.de(e.getStatut(), e.getCode(), e.getMessage());
    }

    @ExceptionHandler(IaException.class)
    public ResponseEntity<ErreurApi> ia(IaException e) {
        log.warn("Erreur IA [{}] : {}", e.getType(), e.getMessage());
        return ErreurApi.de(e.getType().statutHttp(), "IA_" + e.getType().name(), e.getType().messageUtilisateur());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErreurApi> validation(MethodArgumentNotValidException e) {
        String detail = e.getBindingResult().getFieldErrors().stream()
                .map(f -> f.getField() + " : " + f.getDefaultMessage())
                .collect(Collectors.joining(" ; "));
        return ErreurApi.de(HttpStatus.BAD_REQUEST, "VALIDATION", detail);
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class,
            MissingServletRequestParameterException.class})
    public ResponseEntity<ErreurApi> requeteInvalide(Exception e) {
        return ErreurApi.de(HttpStatus.BAD_REQUEST, "REQUETE_INVALIDE", "Requete invalide : verifiez les donnees envoyees");
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErreurApi> introuvable(NoResourceFoundException e) {
        return ErreurApi.de(HttpStatus.NOT_FOUND, "INTROUVABLE", "Ressource introuvable");
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErreurApi> interdit(AccessDeniedException e) {
        return ErreurApi.de(HttpStatus.FORBIDDEN, "INTERDIT", "Acces refuse");
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErreurApi> inattendue(Exception e) {
        log.error("Erreur inattendue", e);
        return ErreurApi.de(HttpStatus.INTERNAL_SERVER_ERROR, "ERREUR_INTERNE", "Une erreur inattendue est survenue");
    }
}
