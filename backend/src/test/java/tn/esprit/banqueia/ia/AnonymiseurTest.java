package tn.esprit.banqueia.ia;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AnonymiseurTest {

    private final Anonymiseur anonymiseur = new Anonymiseur();

    @Test
    void masqueLesNomsDuClient() {
        String r = anonymiseur.anonymiser("VIR SALAIRE ACME - Amira Ben Salah", List.of("Amira", "Ben Salah"));
        assertThat(r).doesNotContain("Amira").doesNotContain("Ben Salah").contains("[NOM]");
    }

    @Test
    void masqueEmailIbanCarteEtTelephone() {
        assertThat(anonymiseur.anonymiser("contact amira.bs@gmail.com")).isEqualTo("contact [EMAIL]");
        assertThat(anonymiseur.anonymiser("IBAN TN59 1000 6035 1835 9847 8831 recu")).isEqualTo("IBAN [IBAN] recu");
        assertThat(anonymiseur.anonymiser("carte 4970 1234 5678 9012")).isEqualTo("carte [NUMERO]");
        assertThat(anonymiseur.anonymiser("tel +216 98 765 432")).isEqualTo("tel [NUMERO]");
        assertThat(anonymiseur.anonymiser("OOREDOO RECHARGE 55123456")).isEqualTo("OOREDOO RECHARGE [NUMERO]");
    }

    @Test
    void masqueLeNomDuTiersDansUnVirement() {
        assertThat(anonymiseur.anonymiser("VIR RECU DE SAMI TRABELSI")).isEqualTo("VIR RECU DE [TIERS]");
    }

    @Test
    void masqueLesCodesPinEtMotsDePasse() {
        assertThat(anonymiseur.anonymiser("mon code PIN est 1234 merci")).isEqualTo("mon code PIN est [SECRET] merci");
        assertThat(anonymiseur.anonymiser("PIN 0000")).isEqualTo("PIN [SECRET]");
        assertThat(anonymiseur.anonymiser("Mot de passe : Azerty2026!")).isEqualTo("Mot de passe : [SECRET]");
        assertThat(anonymiseur.anonymiser("mdp=secret123, je l'ai oublie")).isEqualTo("mdp=[SECRET], je l'ai oublie");
        assertThat(anonymiseur.anonymiser("le CVV est 123")).isEqualTo("le CVV est [SECRET]");
        assertThat(anonymiseur.anonymiser("code de vérification 482913")).isEqualTo("code de vérification [SECRET]");
    }

    @Test
    void neMasquePasUneQuestionSurLeMotDePasse() {
        assertThat(anonymiseur.anonymiser("J'ai oublie mon mot de passe, que faire ?"))
                .isEqualTo("J'ai oublie mon mot de passe, que faire ?");
        assertThat(anonymiseur.anonymiser("Comment changer mon code PIN ?")).isEqualTo("Comment changer mon code PIN ?");
    }

    @Test
    void neMasquePasLesMontantsNiLesLibellesOrdinaires() {
        assertThat(anonymiseur.anonymiser("Solde 12345.500 TND")).isEqualTo("Solde 12345.500 TND");
        assertThat(anonymiseur.anonymiser("Depenses 12 345,250 DT")).isEqualTo("Depenses 12 345,250 DT");
        assertThat(anonymiseur.anonymiser("CB CARREFOUR LA MARSA")).isEqualTo("CB CARREFOUR LA MARSA");
        assertThat(anonymiseur.anonymiser("VIREMENT EPARGNE MENSUEL")).isEqualTo("VIREMENT EPARGNE MENSUEL");
    }

    @Test
    void laVersionLegereGardeLesNumerosCourts() {
        String r = anonymiseur.masquerIdentifiantsBancaires("Appelez le 71 000 000, carte 4970123456789012");
        assertThat(r).isEqualTo("Appelez le 71 000 000, carte [NUMERO]");
    }

    @Test
    void masqueUnNumeroDeCompte() {
        assertThat(Anonymiseur.masquerNumero("TN5910006035183598478831")).isEqualTo("****8831");
    }
}
