package tn.esprit.banqueia.ia;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import tn.esprit.banqueia.config.AppProperties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

/** Verifie la gestion des erreurs d'appel a l'API (cle absente, quota, panne) sans appeler le vrai service. */
class GeminiClientTest {

    private static final String URL = "https://api.test/v1beta/models/gemini-test:generateContent";

    private MockRestServiceServer serveur;
    private GeminiClient client;

    @BeforeEach
    void preparer() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://api.test/v1beta");
        serveur = MockRestServiceServer.bindTo(builder).build();
        client = new GeminiClient(config("cle-de-test"), builder.build(), new ObjectMapper());
    }

    private static AppProperties.Ia config(String cle) {
        return new AppProperties.Ia(cle, "gemini-test", "https://api.test/v1beta", 5, 0.2);
    }

    @Test
    void renvoieLeTexteDuModele() {
        serveur.expect(requestTo(URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("x-goog-api-key", "cle-de-test"))
                .andExpect(jsonPath("$.generationConfig.responseMimeType").value("application/json"))
                .andRespond(withSuccess("""
                        {"candidates":[{"content":{"parts":[{"text":"{\\"ok\\":true}"}]},"finishReason":"STOP"}]}
                        """, MediaType.APPLICATION_JSON));

        assertThat(client.generer("systeme", "message")).isEqualTo("{\"ok\":true}");
        serveur.verify();
    }

    @Test
    void cleAbsenteSansAppelReseau() {
        GeminiClient sansCle = new GeminiClient(config(""), RestClient.create(), new ObjectMapper());
        assertThatThrownBy(() -> sansCle.generer("s", "m"))
                .isInstanceOfSatisfying(IaException.class,
                        e -> assertThat(e.getType()).isEqualTo(IaException.Type.CLE_ABSENTE));
    }

    @Test
    void quotaAtteint() {
        serveur.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));
        assertThatThrownBy(() -> client.generer("s", "m"))
                .isInstanceOfSatisfying(IaException.class,
                        e -> assertThat(e.getType()).isEqualTo(IaException.Type.QUOTA_ATTEINT));
    }

    @Test
    void panneServeurAvecUneNouvelleTentative() {
        serveur.expect(requestTo(URL)).andRespond(withServerError());
        serveur.expect(requestTo(URL)).andRespond(withServerError());
        assertThatThrownBy(() -> client.generer("s", "m"))
                .isInstanceOfSatisfying(IaException.class,
                        e -> assertThat(e.getType()).isEqualTo(IaException.Type.INDISPONIBLE));
        serveur.verify();
    }

    @Test
    void cleColleeAvecEspacesEtGuillemetsEstNettoyee() {
        assertThat(config("  \"AIza-cle\" \r\n").cleApi()).isEqualTo("AIza-cle");
    }

    @Test
    void cleRefuseeParGoogleAvecRaison() {
        String erreur = """
                {"error":{"code":400,"message":"API key not valid. Please pass a valid API key.","status":"INVALID_ARGUMENT",
                 "details":[{"reason":"API_KEY_INVALID"}]}}
                """;
        serveur.expect(requestTo(URL)).andRespond(withBadRequest().body(erreur).contentType(MediaType.APPLICATION_JSON));
        assertThatThrownBy(() -> client.generer("s", "m"))
                .isInstanceOfSatisfying(IaException.class,
                        e -> assertThat(e.getType()).isEqualTo(IaException.Type.CLE_INVALIDE));
        assertThat(client.raisonErreur(erreur)).isEqualTo("INVALID_ARGUMENT : API key not valid. Please pass a valid API key.");
    }

    @Test
    void reponseVideBloqueeParLeFiltre() {
        serveur.expect(requestTo(URL)).andRespond(withSuccess(
                "{\"candidates\":[{\"finishReason\":\"SAFETY\"}]}", MediaType.APPLICATION_JSON));
        assertThatThrownBy(() -> client.generer("s", "m"))
                .isInstanceOfSatisfying(IaException.class,
                        e -> assertThat(e.getType()).isEqualTo(IaException.Type.REPONSE_INVALIDE));
    }
}
