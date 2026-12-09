package tn.esprit.banqueia.ia;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tn.esprit.banqueia.config.AppProperties;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * Client de l'API Google Gemini (endpoint generateContent).
 * La cle est lue depuis la configuration (variable d'environnement GEMINI_API_KEY), jamais dans le code.
 */
@Component
public class GeminiClient implements LlmClient {

    private static final Logger log = LoggerFactory.getLogger(GeminiClient.class);

    private final AppProperties.Ia config;
    private final RestClient http;
    private final ObjectMapper json;

    @Autowired
    public GeminiClient(AppProperties props, RestClient.Builder builder, ObjectMapper json) {
        this.config = props.ia();
        this.json = json;
        Duration delai = Duration.ofSeconds(config.timeoutSecondes());
        HttpClient client = HttpClient.newBuilder().connectTimeout(delai).build();
        JdkClientHttpRequestFactory fabrique = new JdkClientHttpRequestFactory(client);
        fabrique.setReadTimeout(delai);
        this.http = builder.requestFactory(fabrique).baseUrl(config.urlBase()).build();
    }

    /** Constructeur utilise par les tests (RestClient deja branche sur un serveur simule). */
    GeminiClient(AppProperties.Ia config, RestClient http, ObjectMapper json) {
        this.config = config;
        this.http = http;
        this.json = json;
    }

    @Override
    public boolean estConfigure() {
        return config.cleConfiguree();
    }

    @Override
    public String nomModele() {
        return config.modele();
    }

    @Override
    public String generer(String promptSysteme, String message) {
        if (!estConfigure()) {
            throw new IaException(IaException.Type.CLE_ABSENTE, "Variable GEMINI_API_KEY non definie");
        }
        Map<String, Object> corps = Map.of(
                "systemInstruction", Map.of("parts", List.of(Map.of("text", promptSysteme))),
                "contents", List.of(Map.of("role", "user", "parts", List.of(Map.of("text", message)))),
                "generationConfig", Map.of(
                        "temperature", config.temperature(),
                        "responseMimeType", "application/json"));
        try {
            return appeler(corps);
        } catch (IaException e) {
            // Une seule nouvelle tentative pour les erreurs temporaires du serveur.
            if (e.getType() == IaException.Type.INDISPONIBLE) {
                log.info("Gemini indisponible, nouvelle tentative");
                return appeler(corps);
            }
            throw e;
        }
    }

    private String appeler(Map<String, Object> corps) {
        String brut;
        try {
            brut = http.post()
                    .uri("/models/{modele}:generateContent", config.modele())
                    .header("x-goog-api-key", config.cleApi())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(corps)
                    .retrieve()
                    .body(String.class);
        } catch (HttpClientErrorException e) {
            int code = e.getStatusCode().value();
            log.warn("Gemini a refuse l'appel : HTTP {} - {}", code, raisonErreur(e.getResponseBodyAsString()));
            if (code == 429) {
                throw new IaException(IaException.Type.QUOTA_ATTEINT, "HTTP 429 de Gemini", e);
            }
            if (code == 401 || code == 403 || (code == 400 && e.getResponseBodyAsString().contains("API_KEY"))) {
                throw new IaException(IaException.Type.CLE_INVALIDE, "Cle refusee (HTTP " + code + ")", e);
            }
            throw new IaException(IaException.Type.REPONSE_INVALIDE, "Requete refusee (HTTP " + code + ")", e);
        } catch (HttpServerErrorException e) {
            throw new IaException(IaException.Type.INDISPONIBLE, "Erreur serveur Gemini " + e.getStatusCode(), e);
        } catch (ResourceAccessException e) {
            throw new IaException(IaException.Type.DELAI_DEPASSE, "Delai depasse ou reseau indisponible", e);
        } catch (RestClientException e) {
            throw new IaException(IaException.Type.INDISPONIBLE, "Erreur d'appel a Gemini", e);
        }
        return extraireTexte(brut);
    }

    /** Resume l'erreur renvoyee par Google (statut + message, sans la cle) pour le diagnostic. */
    String raisonErreur(String corpsErreur) {
        try {
            JsonNode erreur = json.readTree(corpsErreur).path("error");
            String message = erreur.path("message").asText("");
            return erreur.path("status").asText("?") + " : "
                    + (message.length() > 200 ? message.substring(0, 200) + "..." : message);
        } catch (Exception ex) {
            return "corps d'erreur illisible";
        }
    }

    /** Lit candidates[0].content.parts[*].text dans la reponse de Gemini. */
    String extraireTexte(String brut) {
        try {
            JsonNode racine = json.readTree(brut == null ? "" : brut);
            JsonNode parts = racine.path("candidates").path(0).path("content").path("parts");
            StringBuilder texte = new StringBuilder();
            for (JsonNode part : parts) {
                texte.append(part.path("text").asText(""));
            }
            if (texte.isEmpty()) {
                String raison = racine.path("candidates").path(0).path("finishReason").asText("inconnue");
                throw new IaException(IaException.Type.REPONSE_INVALIDE, "Reponse vide (finishReason=" + raison + ")");
            }
            return texte.toString();
        } catch (IaException e) {
            throw e;
        } catch (Exception e) {
            throw new IaException(IaException.Type.REPONSE_INVALIDE, "Reponse Gemini illisible", e);
        }
    }
}
