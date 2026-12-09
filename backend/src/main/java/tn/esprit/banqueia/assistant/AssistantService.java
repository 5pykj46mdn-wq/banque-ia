package tn.esprit.banqueia.assistant;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.banqueia.analyse.AnalyseService;
import tn.esprit.banqueia.commun.ApiException;
import tn.esprit.banqueia.compte.CompteService;
import tn.esprit.banqueia.ia.Anonymiseur;
import tn.esprit.banqueia.ia.CataloguePrompts;
import tn.esprit.banqueia.ia.ServiceIa;
import tn.esprit.banqueia.transaction.Transaction;
import tn.esprit.banqueia.transaction.TransactionRepository;
import tn.esprit.banqueia.utilisateur.Utilisateur;
import tn.esprit.banqueia.utilisateur.UtilisateurRepository;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.YearMonth;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Module 2 - Assistant bancaire (chatbot).
 * <p>
 * Approche "RAG simple" : on fournit au LLM un CONTEXTE_CLIENT construit par le back-end (anonymise) et la FAQ
 * de la banque ; le modele repond uniquement a partir de ces deux sources.
 * Protections : anonymisation de la question, delimiteurs contre l'injection de prompt, historique limite,
 * validation de la sortie, masquage des numeros dans la reponse.
 */
@Service
public class AssistantService {

    public record MessageHistorique(
            @NotNull @Pattern(regexp = "client|assistant") String role,
            @NotBlank @Size(max = 1200) String texte) { }

    public record Question(
            @NotBlank @Size(max = 500) String message,
            @Size(max = 6) List<@Valid MessageHistorique> historique) { }

    /** Sortie attendue du LLM. */
    public record ReponseIa(
            @NotBlank @Size(max = 1200) String reponse,
            @NotNull @Pattern(regexp = "SOLDE|DEPENSES|OPERATIONS|PROCEDURE|CONSEIL|SECURITE|HORS_SUJET|AUTRE")
            String intention,
            @Size(max = 3) List<@NotBlank @Size(max = 120) String> suggestions) { }

    public record Reponse(String reponse, String intention, List<String> suggestions) { }

    private final ServiceIa serviceIa;
    private final CataloguePrompts prompts;
    private final Anonymiseur anonymiseur;
    private final CompteService compteService;
    private final AnalyseService analyseService;
    private final TransactionRepository transactions;
    private final UtilisateurRepository utilisateurs;
    private final String faq;

    public AssistantService(ServiceIa serviceIa, CataloguePrompts prompts, Anonymiseur anonymiseur,
                            CompteService compteService, AnalyseService analyseService,
                            TransactionRepository transactions, UtilisateurRepository utilisateurs) {
        this.serviceIa = serviceIa;
        this.prompts = prompts;
        this.anonymiseur = anonymiseur;
        this.compteService = compteService;
        this.analyseService = analyseService;
        this.transactions = transactions;
        this.utilisateurs = utilisateurs;
        this.faq = lireFaq();
    }

    @Transactional(readOnly = true)
    public Reponse repondre(Long utilisateurId, Question question) {
        Utilisateur client = utilisateurs.findById(utilisateurId)
                .orElseThrow(() -> ApiException.introuvable("Utilisateur"));
        List<String> noms = List.of(client.getNom(), client.getPrenom());

        String message = """
                CONTEXTE_CLIENT :
                %s

                FAQ_BANQUE :
                %s

                HISTORIQUE_RECENT :
                %s

                MESSAGE DU CLIENT :
                <<<%s>>>
                """.formatted(
                contexteClient(utilisateurId, noms),
                faq,
                historique(question.historique(), noms),
                nettoyer(anonymiseur.anonymiser(question.message(), noms)));

        ReponseIa r = serviceIa.executer(utilisateurId, CataloguePrompts.ASSISTANT,
                prompts.get(CataloguePrompts.ASSISTANT), message, ReponseIa.class);

        // Defense en profondeur : meme si le modele se trompait, aucun numero long ne part vers l'ecran.
        String texte = anonymiseur.masquerIdentifiantsBancaires(r.reponse());
        return new Reponse(texte, r.intention(), r.suggestions() == null ? List.of() : r.suggestions());
    }

    /** Resume anonymise : types de comptes et soldes, depenses du mois, 5 dernieres operations. */
    String contexteClient(Long utilisateurId, List<String> noms) {
        StringBuilder sb = new StringBuilder();
        sb.append("Comptes :\n");
        compteService.comptesDe(utilisateurId).forEach(c -> sb.append("- ")
                .append(c.libelle()).append(" (").append(c.type()).append(", ").append(c.statut()).append(") : ")
                .append(c.solde().toPlainString()).append(" TND\n"));

        YearMonth mois = YearMonth.now();
        AnalyseService.BilanMensuel bilan = analyseService.bilan(utilisateurId, mois, false);
        var s = bilan.statistiques();
        sb.append("Mois en cours (").append(mois).append(") : revenus ").append(s.revenus().toPlainString())
                .append(" TND, depenses ").append(s.depenses().toPlainString()).append(" TND\n");
        sb.append("Depenses du mois par categorie : ").append(s.parCategorie().stream()
                .map(d -> d.libelle() + " " + d.montant().toPlainString() + " TND")
                .collect(Collectors.joining(", "))).append('\n');
        var p = bilan.moisPrecedent();
        sb.append("Mois precedent (").append(p.mois()).append(") : revenus ").append(p.revenus().toPlainString())
                .append(" TND, depenses ").append(p.depenses().toPlainString()).append(" TND\n");
        sb.append("Depenses du mois precedent par categorie : ").append(p.parCategorie().stream()
                .map(d -> d.libelle() + " " + d.montant().toPlainString() + " TND")
                .collect(Collectors.joining(", "))).append('\n');

        sb.append("5 dernieres operations :\n");
        for (Transaction t : transactions.findTop5ByCompteProprietaireIdOrderByDateOperationDescIdDesc(utilisateurId)) {
            sb.append("- ").append(t.getDateOperation()).append(" | ")
                    .append(anonymiseur.anonymiser(t.getLibelle(), noms)).append(" | ")
                    .append(t.getMontant().toPlainString()).append(" TND | ")
                    .append(t.getCategorie() == null ? "non classee" : t.getCategorie().getLibelle()).append('\n');
        }
        return sb.toString();
    }

    private String historique(List<MessageHistorique> historique, List<String> noms) {
        if (historique == null || historique.isEmpty()) {
            return "(aucun)";
        }
        return historique.stream()
                .map(m -> m.role() + " : " + nettoyer(anonymiseur.anonymiser(m.texte(), noms)))
                .collect(Collectors.joining("\n"));
    }

    /** Empeche le client de "fermer" lui-meme le bloc delimite par <<< >>>. */
    static String nettoyer(String texte) {
        return texte == null ? "" : texte.replace("<<<", "").replace(">>>", "");
    }

    private static String lireFaq() {
        try {
            return new ClassPathResource("faq-banque.md").getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
