package tn.esprit.banqueia.transaction;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Classification par mots-cles, SANS IA. Sert de solution de repli quand le LLM est indisponible
 * (pas de cle, quota atteint, delai depasse) ou quand sa reponse est invalide : l'application reste utilisable.
 */
@Component
public class ClassificateurRegles {

    private static final Map<Categorie, List<String>> MOTS_CLES = new LinkedHashMap<>();

    static {
        MOTS_CLES.put(Categorie.SALAIRE, List.of("salaire", "paie", "remuneration"));
        MOTS_CLES.put(Categorie.RETRAIT, List.of("retrait", "dab", "gab"));
        MOTS_CLES.put(Categorie.FACTURES, List.of("steg", "sonede", "facture"));
        MOTS_CLES.put(Categorie.TELECOM, List.of("ooredoo", "orange", "tunisie telecom", "topnet", "recharge"));
        MOTS_CLES.put(Categorie.ABONNEMENTS, List.of("netflix", "spotify", "abonnement", "youtube", "icloud"));
        MOTS_CLES.put(Categorie.ALIMENTATION, List.of("carrefour", "monoprix", "magasin general", "aziza",
                "geant", "superette", "boulangerie", "marche"));
        MOTS_CLES.put(Categorie.RESTAURANTS, List.of("restaurant", "cafe", "pizza", "snack", "kfc", "baguette"));
        MOTS_CLES.put(Categorie.TRANSPORT, List.of("bolt", "taxi", "agil", "total", "shell", "station",
                "sncft", "transtu", "metro", "peage", "carburant"));
        MOTS_CLES.put(Categorie.LOGEMENT, List.of("loyer", "syndic", "location appartement"));
        MOTS_CLES.put(Categorie.SANTE, List.of("pharmacie", "clinique", "docteur", "dr ", "laboratoire", "cnam"));
        MOTS_CLES.put(Categorie.EDUCATION, List.of("esprit", "universite", "ecole", "librairie", "formation"));
        MOTS_CLES.put(Categorie.LOISIRS, List.of("cinema", "pathe", "salle de sport", "gym", "voyage", "hotel"));
        MOTS_CLES.put(Categorie.SHOPPING, List.of("zara", "mango", "jumia", "decathlon", "vetement", "mytek"));
        MOTS_CLES.put(Categorie.EPARGNE, List.of("epargne", "placement"));
        MOTS_CLES.put(Categorie.VIREMENT, List.of("virement", "vir "));
    }

    public Categorie classer(String libelle, BigDecimal montant) {
        String texte = normaliser(libelle);
        for (Map.Entry<Categorie, List<String>> entree : MOTS_CLES.entrySet()) {
            for (String mot : entree.getValue()) {
                if (texte.contains(mot)) {
                    return entree.getKey();
                }
            }
        }
        return montant != null && montant.signum() > 0 ? Categorie.VIREMENT : Categorie.AUTRE;
    }

    /** Minuscules et sans accents, pour comparer "Electricite" et "électricité". */
    static String normaliser(String texte) {
        String sansAccents = Normalizer.normalize(texte == null ? "" : texte, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
        return " " + sansAccents.toLowerCase(Locale.ROOT) + " ";
    }
}
