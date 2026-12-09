package tn.esprit.banqueia.analyse;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.banqueia.ia.CataloguePrompts;
import tn.esprit.banqueia.ia.IaException;
import tn.esprit.banqueia.ia.ServiceIa;
import tn.esprit.banqueia.transaction.Categorie;
import tn.esprit.banqueia.transaction.Transaction;
import tn.esprit.banqueia.transaction.TransactionRepository;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.*;

/**
 * Module 1 (suite) - Bilan mensuel des depenses.
 * <p>
 * Tous les CHIFFRES sont calcules par le back-end ; le LLM ne recoit que ces agregats (aucun libelle, aucun nom)
 * et ne redige que le TEXTE (resume, constats, conseils). Ainsi l'IA ne peut pas inventer de montant.
 */
@Service
public class AnalyseService {

    public record DepenseCategorie(Categorie categorie, String libelle, BigDecimal montant, double part) { }

    public record Statistiques(String mois, BigDecimal revenus, BigDecimal depenses, BigDecimal solde,
                               List<DepenseCategorie> parCategorie, int nbOperations, int nbNonClassees) { }

    /** Sortie attendue du LLM, validee avant affichage. */
    public record TexteIa(
            @NotBlank @Size(max = 600) String resume,
            @JsonAlias("points_cles") @NotNull @Size(min = 1, max = 4) List<@NotBlank @Size(max = 200) String> pointsCles,
            @NotNull @Size(min = 1, max = 3) List<@Valid Conseil> conseils,
            @Size(max = 250) String alerte) { }

    public record Conseil(@NotBlank @Size(max = 80) String titre, @NotBlank @Size(max = 300) String detail) { }

    public record BilanMensuel(Statistiques statistiques, Statistiques moisPrecedent, TexteIa analyseIa,
                               boolean iaDisponible, String messageIa) { }

    private final TransactionRepository transactions;
    private final ServiceIa serviceIa;
    private final CataloguePrompts prompts;
    private final ObjectMapper json;

    public AnalyseService(TransactionRepository transactions, ServiceIa serviceIa, CataloguePrompts prompts,
                          ObjectMapper json) {
        this.transactions = transactions;
        this.serviceIa = serviceIa;
        this.prompts = prompts;
        this.json = json;
    }

    @Transactional(readOnly = true)
    public BilanMensuel bilan(Long utilisateurId, YearMonth mois, boolean avecIa) {
        Statistiques actuel = statistiques(utilisateurId, mois);
        Statistiques precedent = statistiques(utilisateurId, mois.minusMonths(1));

        if (!avecIa) {
            return new BilanMensuel(actuel, precedent, null, serviceIa.estDisponible(), null);
        }
        if (actuel.nbOperations() == 0) {
            return new BilanMensuel(actuel, precedent, null, serviceIa.estDisponible(),
                    "Aucune operation ce mois-ci : rien a analyser.");
        }
        try {
            TexteIa texte = serviceIa.executer(utilisateurId, CataloguePrompts.ANALYSE_MENSUELLE,
                    prompts.get(CataloguePrompts.ANALYSE_MENSUELLE), messagePourIa(actuel, precedent), TexteIa.class);
            return new BilanMensuel(actuel, precedent, texte, true, null);
        } catch (IaException e) {
            return new BilanMensuel(actuel, precedent, null, false, e.getType().messageUtilisateur());
        }
    }

    Statistiques statistiques(Long utilisateurId, YearMonth mois) {
        List<Transaction> liste = transactions.rechercher(utilisateurId, null, mois.atDay(1), mois.atEndOfMonth());
        BigDecimal revenus = BigDecimal.ZERO;
        BigDecimal depenses = BigDecimal.ZERO;
        Map<Categorie, BigDecimal> parCategorie = new EnumMap<>(Categorie.class);
        int nonClassees = 0;
        for (Transaction t : liste) {
            if (t.estDebit()) {
                BigDecimal m = t.getMontant().abs();
                depenses = depenses.add(m);
                Categorie c = t.getCategorie() == null ? Categorie.AUTRE : t.getCategorie();
                parCategorie.merge(c, m, BigDecimal::add);
            } else {
                revenus = revenus.add(t.getMontant());
            }
            if (t.getCategorie() == null) {
                nonClassees++;
            }
        }
        final BigDecimal totalDepenses = depenses;
        List<DepenseCategorie> details = parCategorie.entrySet().stream()
                .map(e -> new DepenseCategorie(e.getKey(), e.getKey().getLibelle(), e.getValue(),
                        totalDepenses.signum() == 0 ? 0 : e.getValue().doubleValue() / totalDepenses.doubleValue()))
                .sorted(Comparator.comparing(DepenseCategorie::montant).reversed())
                .toList();
        return new Statistiques(mois.toString(), revenus, depenses, revenus.subtract(depenses), details,
                liste.size(), nonClassees);
    }

    /** Uniquement des agregats : pas de libelle d'operation, pas de nom, pas de numero de compte. */
    private String messagePourIa(Statistiques actuel, Statistiques precedent) {
        Map<String, Object> donnees = new LinkedHashMap<>();
        donnees.put("mois", actuel.mois());
        donnees.put("revenus_tnd", actuel.revenus());
        donnees.put("depenses_tnd", actuel.depenses());
        donnees.put("depenses_par_categorie_tnd", versMap(actuel));
        donnees.put("mois_precedent", Map.of(
                "mois", precedent.mois(),
                "revenus_tnd", precedent.revenus(),
                "depenses_tnd", precedent.depenses(),
                "depenses_par_categorie_tnd", versMap(precedent)));
        try {
            return json.writeValueAsString(donnees);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Map<String, BigDecimal> versMap(Statistiques s) {
        Map<String, BigDecimal> map = new LinkedHashMap<>();
        s.parCategorie().forEach(d -> map.put(d.categorie().name(), d.montant()));
        return map;
    }
}
