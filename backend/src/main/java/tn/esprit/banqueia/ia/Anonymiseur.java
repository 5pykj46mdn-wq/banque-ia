package tn.esprit.banqueia.ia;

import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.regex.Pattern;

/**
 * Retire les donnees personnelles d'un texte AVANT de l'envoyer au LLM
 * (regle du sujet : jamais de donnees personnelles brutes envoyees au modele).
 * <p>
 * Ordre important : on traite d'abord les motifs les plus longs (IBAN, cartes) puis les plus courts (telephones).
 */
@Component
public class Anonymiseur {

    private static final Pattern EMAIL = Pattern.compile("[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+");
    /** IBAN : 2 lettres + 2 chiffres + 10 a 30 caracteres (espaces autorises). */
    private static final Pattern IBAN = Pattern.compile("\\b[A-Z]{2}\\d{2}(?:[ ]?[A-Z0-9]){10,30}\\b");
    /** Numero de carte ou RIB : 13 a 20 chiffres, groupes par espaces ou tirets possibles. */
    private static final Pattern NUMERO_LONG = Pattern.compile("\\b\\d(?:[ -]?\\d){12,19}\\b");
    /**
     * Telephone tunisien : +216 ou 00216 facultatif, puis 8 chiffres. Couvre aussi les CIN (8 chiffres).
     * Les lookarounds evitent de masquer un montant ("12345.500 TND", "12 345,250 DT").
     */
    private static final Pattern TELEPHONE_OU_CIN = Pattern.compile(
            "(?:(?:\\+216|00216)[ ]?)?(?<![\\d.,])\\b\\d{2}[ .]?\\d{3}[ .]?\\d{3}\\b(?![.,]\\d)(?!\\s?(?:TND|DT|dinar))",
            Pattern.CASE_INSENSITIVE);

    /** Mots qui annoncent un secret : code PIN, mot de passe, CVV, code de verification... */
    private static final String MOT_SECRET =
            "(code\\s+pin|pin|mot\\s+de\\s+passe|mdp|password|cvv|cvc|cryptogramme"
            + "|code\\s+(?:secret|confidentiel|otp|sms|de\\s+v[ée]rification|de\\s+s[ée]curit[ée]|de\\s+confirmation))\\b";
    /** "mon code PIN est 1234", "mot de passe : Azerty12", "mdp=x" : la valeur apres le separateur est masquee. */
    private static final Pattern SECRET_AVEC_SEPARATEUR = Pattern.compile(
            "\\b" + MOT_SECRET + "(\\s*(?:est\\b|:|=)\\s*(?:le\\s+|bien\\s+)?)[^\\s,;]+",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    /** "PIN 1234", "code de verification 482913" : le nombre qui suit est masque. */
    private static final Pattern SECRET_NUMERIQUE = Pattern.compile(
            "\\b" + MOT_SECRET + "(\\s+)\\d{3,8}\\b",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    /** Nom du tiers dans un libelle de virement : "VIR RECU DE SAMI TRABELSI" -> "VIR RECU DE [TIERS]". */
    private static final Pattern TIERS_VIREMENT = Pattern.compile(
            "\\b(VIR(?:EMENT)?(?:\\s+(?:RECU|EMIS))?\\s+(?:DE|A|VERS|POUR))\\s+[\\p{L}' -]+",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    public String anonymiser(String texte) {
        return anonymiser(texte, java.util.List.of());
    }

    /**
     * @param nomsConnus noms et prenoms a masquer (ex. ceux du client connecte)
     */
    public String anonymiser(String texte, Collection<String> nomsConnus) {
        if (texte == null || texte.isBlank()) {
            return texte;
        }
        // Les secrets d'abord : sinon un PIN a 8 chiffres serait seulement vu comme un [NUMERO].
        String resultat = SECRET_AVEC_SEPARATEUR.matcher(texte).replaceAll("$1$2[SECRET]");
        resultat = SECRET_NUMERIQUE.matcher(resultat).replaceAll("$1$2[SECRET]");
        resultat = EMAIL.matcher(resultat).replaceAll("[EMAIL]");
        resultat = TIERS_VIREMENT.matcher(resultat).replaceAll("$1 [TIERS]");
        resultat = IBAN.matcher(resultat).replaceAll("[IBAN]");
        resultat = NUMERO_LONG.matcher(resultat).replaceAll("[NUMERO]");
        resultat = TELEPHONE_OU_CIN.matcher(resultat).replaceAll("[NUMERO]");
        for (String nom : nomsConnus) {
            if (nom != null && nom.length() >= 2) {
                resultat = Pattern.compile("\\b" + Pattern.quote(nom) + "\\b", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE)
                        .matcher(resultat).replaceAll("[NOM]");
            }
        }
        return resultat;
    }

    /**
     * Version legere pour les textes produits par le LLM : masque e-mails, IBAN et numeros de carte/RIB,
     * mais laisse les montants et les numeros courts (ex. le service d'opposition de la FAQ).
     */
    public String masquerIdentifiantsBancaires(String texte) {
        if (texte == null || texte.isBlank()) {
            return texte;
        }
        String resultat = EMAIL.matcher(texte).replaceAll("[EMAIL]");
        resultat = IBAN.matcher(resultat).replaceAll("[IBAN]");
        return NUMERO_LONG.matcher(resultat).replaceAll("[NUMERO]");
    }

    /** Masque un numero de compte pour l'affichage : on ne garde que les 4 derniers caracteres. */
    public static String masquerNumero(String numero) {
        if (numero == null || numero.length() <= 4) {
            return "****";
        }
        return "****" + numero.substring(numero.length() - 4);
    }
}
