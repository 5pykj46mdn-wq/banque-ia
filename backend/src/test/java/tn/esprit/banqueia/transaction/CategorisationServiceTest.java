package tn.esprit.banqueia.transaction;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;
import tn.esprit.banqueia.compte.Compte;
import tn.esprit.banqueia.ia.*;
import tn.esprit.banqueia.utilisateur.Role;
import tn.esprit.banqueia.utilisateur.Utilisateur;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * Teste toute la chaine de categorisation avec un faux LLM :
 * anonymisation des donnees envoyees, validation de la sortie, repli sur les regles.
 */
class CategorisationServiceTest {

    /** Faux LLM : renvoie une reponse fixee et memorise ce qu'on lui a envoye. */
    static class FauxLlm implements LlmClient {
        final List<String> messagesRecus = new ArrayList<>();
        String reponse;
        IaException erreur;

        @Override
        public String generer(String promptSysteme, String message) {
            messagesRecus.add(message);
            if (erreur != null) {
                throw erreur;
            }
            return reponse;
        }

        @Override public boolean estConfigure() { return true; }
        @Override public String nomModele() { return "faux-modele"; }
    }

    private final FauxLlm llm = new FauxLlm();
    private final ObjectMapper json = new ObjectMapper();
    private final CategorisationService service = new CategorisationService(
            new ServiceIa(llm, new ValidateurReponseIa(json, Validation.buildDefaultValidatorFactory().getValidator()),
                    mock(AppelIaRepository.class)),
            new CataloguePrompts(), new Anonymiseur(), new ClassificateurRegles(), json);

    private final Utilisateur client = new Utilisateur("Ben Salah", "Amira", "a@test.tn", "x", Role.CLIENT);
    private final Compte compte = new Compte("TN00", "Courant", Compte.Type.COURANT, BigDecimal.TEN, client);

    private Transaction op(String libelle, String montant) {
        return new Transaction(compte, LocalDate.now(), libelle, new BigDecimal(montant));
    }

    @Test
    void classeAvecLIaEtNEnvoieAucuneDonneePersonnelle() {
        llm.reponse = """
                {"resultats":[
                  {"index":0,"categorie":"SALAIRE","confiance":0.97,"justification":"Virement de salaire"},
                  {"index":1,"categorie":"TELECOM","confiance":0.9,"justification":"Recharge telephonique"}]}""";
        List<Transaction> ops = List.of(op("VIR SALAIRE ACME - AMIRA BEN SALAH", "2850"),
                op("OOREDOO RECHARGE 55123456", "-30"));

        CategorisationService.Bilan bilan = service.categoriser(client, ops);

        assertThat(bilan.classeesParIa()).isEqualTo(2);
        assertThat(ops.get(0).getCategorie()).isEqualTo(Categorie.SALAIRE);
        assertThat(ops.get(0).getSourceCategorie()).isEqualTo(Transaction.SourceCategorie.IA);
        String envoye = llm.messagesRecus.get(0);
        assertThat(envoye).doesNotContainIgnoringCase("amira").doesNotContainIgnoringCase("ben salah")
                .doesNotContain("55123456");
    }

    @Test
    void lesOperationsOublieesParLIaSontClasseesParLesRegles() {
        llm.reponse = "{\"resultats\":[{\"index\":0,\"categorie\":\"ALIMENTATION\",\"confiance\":0.8}]}";
        List<Transaction> ops = List.of(op("CB CARREFOUR LA MARSA", "-50"), op("STEG FACTURE", "-90"));

        CategorisationService.Bilan bilan = service.categoriser(client, ops);

        assertThat(bilan.classeesParIa()).isEqualTo(1);
        assertThat(bilan.classeesParRegles()).isEqualTo(1);
        assertThat(ops.get(1).getCategorie()).isEqualTo(Categorie.FACTURES);
        assertThat(ops.get(1).getSourceCategorie()).isEqualTo(Transaction.SourceCategorie.REGLES);
    }

    @Test
    void sansIaLApplicationResteUtilisable() {
        llm.erreur = new IaException(IaException.Type.QUOTA_ATTEINT, "429");
        List<Transaction> ops = List.of(op("NETFLIX.COM", "-38"), op("PHARMACIE CENTRALE", "-20"));

        CategorisationService.Bilan bilan = service.categoriser(client, ops);

        assertThat(bilan.classeesParRegles()).isEqualTo(2);
        assertThat(bilan.message()).contains("quota");
        assertThat(ops).extracting(Transaction::getCategorie)
                .containsExactly(Categorie.ABONNEMENTS, Categorie.SANTE);
    }

    @Test
    void uneReponseInvalideDeuxFoisDeclencheLeRepli() {
        llm.reponse = "{\"resultats\":[{\"index\":0,\"categorie\":\"CRYPTO\",\"confiance\":0.8}]}";
        List<Transaction> ops = List.of(op("BOLT TRIP TUNIS", "-14"));

        service.categoriser(client, ops);

        assertThat(llm.messagesRecus).hasSize(2); // une nouvelle tentative avec rappel du format
        assertThat(ops.get(0).getCategorie()).isEqualTo(Categorie.TRANSPORT);
        assertThat(ops.get(0).getSourceCategorie()).isEqualTo(Transaction.SourceCategorie.REGLES);
    }

    @Test
    void ignoreLesIndexInconnusOuEnDouble() {
        llm.reponse = """
                {"resultats":[{"index":0,"categorie":"LOISIRS","confiance":0.9},
                              {"index":0,"categorie":"AUTRE","confiance":0.9},
                              {"index":9,"categorie":"AUTRE","confiance":0.9}]}""";
        List<Transaction> ops = List.of(op("PATHE TUNIS CITY", "-24"));

        CategorisationService.Bilan bilan = service.categoriser(client, ops);

        assertThat(bilan.classeesParIa()).isEqualTo(1);
        assertThat(ops.get(0).getCategorie()).isEqualTo(Categorie.LOISIRS);
    }
}
