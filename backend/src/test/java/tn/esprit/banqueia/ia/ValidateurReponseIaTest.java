package tn.esprit.banqueia.ia;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;
import tn.esprit.banqueia.transaction.CategorisationService.ResultatIa;
import tn.esprit.banqueia.transaction.Categorie;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ValidateurReponseIaTest {

    private final ValidateurReponseIa validateur = new ValidateurReponseIa(
            new ObjectMapper(), Validation.buildDefaultValidatorFactory().getValidator());

    @Test
    void accepteUnJsonConformeMemeEntoureDeBalises() {
        String brut = """
                ```json
                {"resultats": [{"index": 0, "categorie": "ALIMENTATION", "confiance": 0.9, "justification": "Supermarche"}]}
                ```""";
        ResultatIa r = validateur.valider(brut, ResultatIa.class);
        assertThat(r.resultats()).hasSize(1);
        assertThat(r.resultats().get(0).categorie()).isEqualTo(Categorie.ALIMENTATION);
    }

    @Test
    void refuseUneCategorieInventee() {
        String brut = "{\"resultats\": [{\"index\": 0, \"categorie\": \"CRYPTO\", \"confiance\": 0.9}]}";
        assertThatThrownBy(() -> validateur.valider(brut, ResultatIa.class))
                .isInstanceOf(IaException.class)
                .extracting(e -> ((IaException) e).getType())
                .isEqualTo(IaException.Type.REPONSE_INVALIDE);
    }

    @Test
    void refuseUneConfianceHorsBornes() {
        String brut = "{\"resultats\": [{\"index\": 0, \"categorie\": \"AUTRE\", \"confiance\": 7}]}";
        assertThatThrownBy(() -> validateur.valider(brut, ResultatIa.class)).isInstanceOf(IaException.class);
    }

    @Test
    void refuseUnChampInconnuEtUnTexteLibre() {
        assertThatThrownBy(() -> validateur.valider("{\"resultats\": [], \"pirate\": true}", ResultatIa.class))
                .isInstanceOf(IaException.class);
        assertThatThrownBy(() -> validateur.valider("Desole, je ne peux pas.", ResultatIa.class))
                .isInstanceOf(IaException.class);
    }
}
