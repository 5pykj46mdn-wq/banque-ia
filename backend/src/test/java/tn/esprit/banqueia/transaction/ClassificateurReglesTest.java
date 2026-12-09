package tn.esprit.banqueia.transaction;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class ClassificateurReglesTest {

    private final ClassificateurRegles regles = new ClassificateurRegles();

    @ParameterizedTest
    @CsvSource({
            "CB CARREFOUR LA MARSA, -186.420, ALIMENTATION",
            "STEG FACTURE ELEC ET GAZ, -94.300, FACTURES",
            "OOREDOO RECHARGE, -30, TELECOM",
            "NETFLIX.COM, -38, ABONNEMENTS",
            "RETRAIT DAB ATTIJARI, -200, RETRAIT",
            "VIR SALAIRE ACME SARL, 2850, SALAIRE",
            "Pharmacie Centrale, -42.8, SANTE",
            "Café de la gare, -5, RESTAURANTS",
            "OPERATION INCONNUE, -10, AUTRE",
            "CREDIT INCONNU, 10, VIREMENT"
    })
    void classeSelonLesMotsCles(String libelle, String montant, Categorie attendue) {
        assertThat(regles.classer(libelle, new BigDecimal(montant))).isEqualTo(attendue);
    }
}
