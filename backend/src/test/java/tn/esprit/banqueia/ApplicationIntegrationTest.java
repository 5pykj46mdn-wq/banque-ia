package tn.esprit.banqueia;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Test de bout en bout (base H2 en memoire, sans cle IA) :
 * connexion, securite des routes, consultation, et comportement de repli quand l'IA n'est pas configuree.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ApplicationIntegrationTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    ObjectMapper json;

    private String jeton() throws Exception {
        String reponse = mvc.perform(post("/api/auth/connexion")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"demo@banque-ia.tn\",\"motDePasse\":\"Demo2026!\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + json.readTree(reponse).get("jeton").asText();
    }

    @Test
    void lesRoutesSontProtegees() throws Exception {
        mvc.perform(get("/api/comptes")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/ia/statut")).andExpect(status().isOk())
                .andExpect(jsonPath("$.disponible").value(false));
    }

    @Test
    void mauvaisMotDePasseRefuse() throws Exception {
        mvc.perform(post("/api/auth/connexion")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"demo@banque-ia.tn\",\"motDePasse\":\"faux\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("IDENTIFIANTS_INVALIDES"));
    }

    @Test
    void consulteComptesEtOperations() throws Exception {
        String jeton = jeton();
        mvc.perform(get("/api/comptes").header("Authorization", jeton))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
        mvc.perform(get("/api/transactions").header("Authorization", jeton))
                .andExpect(status().isOk());
    }

    @Test
    void sansCleIaLaCategorisationUtiliseLesRegles() throws Exception {
        String reponse = mvc.perform(post("/api/transactions/categoriser").header("Authorization", jeton()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode bilan = json.readTree(reponse);
        assertThat(bilan.get("classeesParIa").asInt()).isZero();
        if (bilan.get("total").asInt() > 0) { // le mois en cours peut deja etre classe par un autre test
            assertThat(bilan.get("message").asText()).contains("cle API absente");
            assertThat(bilan.get("classeesParRegles").asInt()).isEqualTo(bilan.get("total").asInt());
        }
    }

    @Test
    void sansCleIaLAssistantRenvoieUneErreurClaire() throws Exception {
        mvc.perform(post("/api/assistant/message").header("Authorization", jeton())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"Quel est mon solde ?\"}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("IA_CLE_ABSENTE"));
    }

    @Test
    void creeUneOperationEtLaClasse() throws Exception {
        String jeton = jeton();
        String comptes = mvc.perform(get("/api/comptes").header("Authorization", jeton))
                .andReturn().getResponse().getContentAsString();
        long compteId = json.readTree(comptes).get(0).get("id").asLong();

        mvc.perform(post("/api/transactions").header("Authorization", jeton)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"compteId\":" + compteId
                                + ",\"libelle\":\"CB MONOPRIX LAC 2\",\"montant\":54.300,\"debit\":true}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.transaction.categorie").value("ALIMENTATION"))
                .andExpect(jsonPath("$.transaction.source").value("REGLES"));
    }
}
