package tn.esprit.banqueia.transaction;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import tn.esprit.banqueia.ia.Anonymiseur;
import tn.esprit.banqueia.ia.CataloguePrompts;
import tn.esprit.banqueia.ia.IaException;
import tn.esprit.banqueia.ia.ServiceIa;
import tn.esprit.banqueia.utilisateur.Utilisateur;

import java.util.*;

/**
 * Module 1 - Categorisation intelligente des operations.
 * <p>
 * Flux : libelles ANONYMISES -> LLM (prompt "categorisation") -> sortie VALIDEE (categorie dans la liste fermee,
 * confiance entre 0 et 1) -> repli sur les regles pour toute operation non classee ou si l'IA echoue.
 */
@Service
public class CategorisationService {

    private static final Logger log = LoggerFactory.getLogger(CategorisationService.class);

    /** Au-dela, on decoupe en plusieurs appels pour limiter la taille du prompt. */
    static final int TAILLE_LOT = 25;

    // ----- Format de sortie attendu du LLM (verifie par ValidateurReponseIa) -----
    public record ResultatIa(@NotNull @Size(max = TAILLE_LOT) List<@Valid Ligne> resultats) { }

    public record Ligne(
            @NotNull @Min(0) Integer index,
            @NotNull Categorie categorie,
            @NotNull @DecimalMin("0.0") @DecimalMax("1.0") Double confiance,
            @Size(max = 200) String justification) { }

    /** Donnees envoyees au LLM : aucune donnee personnelle (libelle anonymise, pas de numero de compte). */
    record OperationEnvoyee(int index, String libelle, String montant, String sens) { }

    public record Bilan(int total, int classeesParIa, int classeesParRegles, String message) { }

    private final ServiceIa serviceIa;
    private final CataloguePrompts prompts;
    private final Anonymiseur anonymiseur;
    private final ClassificateurRegles regles;
    private final ObjectMapper json;

    public CategorisationService(ServiceIa serviceIa, CataloguePrompts prompts, Anonymiseur anonymiseur,
                                 ClassificateurRegles regles, ObjectMapper json) {
        this.serviceIa = serviceIa;
        this.prompts = prompts;
        this.anonymiseur = anonymiseur;
        this.regles = regles;
        this.json = json;
    }

    /** Classe les operations (modifie les entites ; l'appelant enregistre dans sa transaction). */
    public Bilan categoriser(Utilisateur client, List<Transaction> operations) {
        if (operations.isEmpty()) {
            return new Bilan(0, 0, 0, "Aucune operation a classer");
        }
        int parIa = 0;
        String messageErreur = null;
        List<String> nomsClient = List.of(client.getNom(), client.getPrenom());

        for (int debut = 0; debut < operations.size(); debut += TAILLE_LOT) {
            List<Transaction> lot = operations.subList(debut, Math.min(debut + TAILLE_LOT, operations.size()));
            try {
                parIa += classerLotAvecIa(client.getId(), lot, nomsClient);
            } catch (IaException e) {
                messageErreur = e.getType().messageUtilisateur();
                log.info("Categorisation IA impossible ({}), repli sur les regles", e.getType());
                break; // inutile d'insister sur les lots suivants
            }
        }

        int parRegles = 0;
        for (Transaction t : operations) {
            if (t.getCategorie() == null) {
                t.classer(regles.classer(t.getLibelle(), t.getMontant()), Transaction.SourceCategorie.REGLES, null, null);
                parRegles++;
            }
        }

        String message = messageErreur == null
                ? parIa + " operation(s) classee(s) par l'IA" + (parRegles > 0 ? ", " + parRegles + " par les regles" : "")
                : messageErreur + " " + parRegles + " operation(s) classee(s) par les regles de secours.";
        return new Bilan(operations.size(), parIa, parRegles, message);
    }

    private int classerLotAvecIa(Long utilisateurId, List<Transaction> lot, List<String> nomsClient) {
        List<OperationEnvoyee> envoi = new ArrayList<>();
        for (int i = 0; i < lot.size(); i++) {
            Transaction t = lot.get(i);
            envoi.add(new OperationEnvoyee(i,
                    anonymiseur.anonymiser(t.getLibelle(), nomsClient),
                    t.getMontant().abs().toPlainString(),
                    t.estDebit() ? "DEBIT" : "CREDIT"));
        }
        String message;
        try {
            message = json.writeValueAsString(envoi);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }

        ResultatIa resultat = serviceIa.executer(utilisateurId, CataloguePrompts.CATEGORISATION,
                prompts.get(CataloguePrompts.CATEGORISATION), message, ResultatIa.class);

        // Controle de coherence : on n'accepte que des index connus, une seule fois chacun.
        Set<Integer> dejaVus = new HashSet<>();
        int classees = 0;
        for (Ligne ligne : resultat.resultats()) {
            if (ligne.index() >= lot.size() || !dejaVus.add(ligne.index())) {
                continue;
            }
            lot.get(ligne.index()).classer(ligne.categorie(), Transaction.SourceCategorie.IA,
                    ligne.confiance(), ligne.justification());
            classees++;
        }
        return classees;
    }
}
