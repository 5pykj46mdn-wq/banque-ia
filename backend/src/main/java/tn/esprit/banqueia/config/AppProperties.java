package tn.esprit.banqueia.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/**
 * Toutes les proprietes "app.*" de application.yml, regroupees et typees.
 */
@ConfigurationProperties(prefix = "app")
public record AppProperties(
        Jwt jwt,
        Securite securite,
        Cors cors,
        boolean donneesDemo,
        Ia ia
) {
    public record Jwt(String secret, int expirationMinutes) { }

    public record Securite(int maxEchecsConnexion, int dureeBlocageMinutes) { }

    public record Cors(List<String> origines) { }

    public record Ia(String cleApi, String modele, String urlBase, int timeoutSecondes, double temperature) {
        public Ia {
            // Une cle collee avec des espaces, un retour a la ligne ou des guillemets est refusee par Google.
            if (cleApi != null) {
                cleApi = cleApi.strip().replaceAll("^[\"']+|[\"']+$", "");
            }
        }

        public boolean cleConfiguree() {
            return cleApi != null && !cleApi.isBlank();
        }
    }
}
