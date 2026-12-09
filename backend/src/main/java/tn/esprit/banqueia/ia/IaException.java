package tn.esprit.banqueia.ia;

import org.springframework.http.HttpStatus;

/**
 * Erreur lors d'un appel au modele d'IA. Chaque type a un message clair pour l'utilisateur
 * (exigence du sujet : gerer timeout, quota, cle absente).
 */
public class IaException extends RuntimeException {

    public enum Type {
        CLE_ABSENTE(HttpStatus.SERVICE_UNAVAILABLE,
                "Le service d'IA n'est pas configure (cle API absente)."),
        CLE_INVALIDE(HttpStatus.SERVICE_UNAVAILABLE,
                "La cle API du service d'IA est refusee."),
        DELAI_DEPASSE(HttpStatus.GATEWAY_TIMEOUT,
                "Le service d'IA met trop de temps a repondre. Reessayez dans un instant."),
        QUOTA_ATTEINT(HttpStatus.TOO_MANY_REQUESTS,
                "Le quota du service d'IA est atteint. Reessayez dans une minute."),
        REPONSE_INVALIDE(HttpStatus.BAD_GATEWAY,
                "Le service d'IA a renvoye une reponse inexploitable."),
        INDISPONIBLE(HttpStatus.SERVICE_UNAVAILABLE,
                "Le service d'IA est momentanement indisponible.");

        private final HttpStatus statutHttp;
        private final String messageUtilisateur;

        Type(HttpStatus statutHttp, String messageUtilisateur) {
            this.statutHttp = statutHttp;
            this.messageUtilisateur = messageUtilisateur;
        }

        public HttpStatus statutHttp() { return statutHttp; }
        public String messageUtilisateur() { return messageUtilisateur; }
    }

    private final Type type;

    public IaException(Type type, String detailTechnique) {
        super(detailTechnique);
        this.type = type;
    }

    public IaException(Type type, String detailTechnique, Throwable cause) {
        super(detailTechnique, cause);
        this.type = type;
    }

    public Type getType() { return type; }
}
