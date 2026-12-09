package tn.esprit.banqueia.commun;

import org.springframework.http.HttpStatus;

/** Erreur metier renvoyee au front-end avec un code HTTP et un code lisible. */
public class ApiException extends RuntimeException {

    private final HttpStatus statut;
    private final String code;

    public ApiException(HttpStatus statut, String code, String message) {
        super(message);
        this.statut = statut;
        this.code = code;
    }

    public HttpStatus getStatut() { return statut; }
    public String getCode() { return code; }

    public static ApiException introuvable(String quoi) {
        return new ApiException(HttpStatus.NOT_FOUND, "INTROUVABLE", quoi + " introuvable");
    }
}
