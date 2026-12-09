package tn.esprit.banqueia.transaction;

import jakarta.validation.constraints.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.banqueia.commun.ApiException;
import tn.esprit.banqueia.compte.Compte;
import tn.esprit.banqueia.compte.CompteService;
import tn.esprit.banqueia.utilisateur.Utilisateur;
import tn.esprit.banqueia.utilisateur.UtilisateurRepository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

@Service
public class TransactionService {

    public record TransactionDto(Long id, Long compteId, String compteLibelle, LocalDate date, String libelle,
                                 BigDecimal montant, Categorie categorie, String categorieLibelle,
                                 Transaction.SourceCategorie source, Double confiance, String justification) {
        public static TransactionDto de(Transaction t) {
            Categorie c = t.getCategorie();
            return new TransactionDto(t.getId(), t.getCompte().getId(), t.getCompte().getLibelle(),
                    t.getDateOperation(), t.getLibelle(), t.getMontant(), c, c == null ? null : c.getLibelle(),
                    t.getSourceCategorie(), t.getConfianceIa(), t.getJustificationIa());
        }
    }

    public record NouvelleOperation(
            @NotNull Long compteId,
            @NotBlank @Size(max = 120) String libelle,
            @NotNull @DecimalMin("0.001") @Digits(integer = 12, fraction = 3) BigDecimal montant,
            @NotNull Boolean debit,
            @PastOrPresent LocalDate date) { }

    public record ResultatCreation(TransactionDto transaction, String messageIa) { }

    private final TransactionRepository transactions;
    private final CompteService compteService;
    private final UtilisateurRepository utilisateurs;
    private final CategorisationService categorisation;

    public TransactionService(TransactionRepository transactions, CompteService compteService,
                              UtilisateurRepository utilisateurs, CategorisationService categorisation) {
        this.transactions = transactions;
        this.compteService = compteService;
        this.utilisateurs = utilisateurs;
        this.categorisation = categorisation;
    }

    @Transactional(readOnly = true)
    public List<TransactionDto> lister(Long utilisateurId, Long compteId, YearMonth mois, Categorie categorie) {
        LocalDate debut = mois == null ? LocalDate.of(2000, 1, 1) : mois.atDay(1);
        LocalDate fin = mois == null ? LocalDate.of(2100, 1, 1) : mois.atEndOfMonth();
        return transactions.rechercher(utilisateurId, compteId, debut, fin).stream()
                .filter(t -> categorie == null || categorie == t.getCategorie())
                .map(TransactionDto::de)
                .toList();
    }

    /** Enregistre une operation, met a jour le solde et la classe aussitot (IA, sinon regles). */
    @Transactional
    public ResultatCreation creer(Long utilisateurId, NouvelleOperation op) {
        Compte compte = compteService.compteDe(utilisateurId, op.compteId());
        BigDecimal montant = op.debit() ? op.montant().negate() : op.montant();
        try {
            compte.appliquerMouvement(montant);
        } catch (IllegalStateException e) {
            throw new ApiException(HttpStatus.CONFLICT, "COMPTE_INACTIF", e.getMessage());
        }
        Transaction t = new Transaction(compte, op.date() == null ? LocalDate.now() : op.date(),
                op.libelle().trim(), montant);
        CategorisationService.Bilan bilan = categorisation.categoriser(client(utilisateurId), List.of(t));
        transactions.save(t);
        return new ResultatCreation(TransactionDto.de(t), bilan.message());
    }

    /** Classe toutes les operations qui n'ont pas encore de categorie. */
    @Transactional
    public CategorisationService.Bilan categoriserNonClassees(Long utilisateurId) {
        List<Transaction> aClasser = transactions.nonClassees(utilisateurId);
        CategorisationService.Bilan bilan = categorisation.categoriser(client(utilisateurId), aClasser);
        transactions.saveAll(aClasser);
        return bilan;
    }

    /** Correction manuelle par le client : elle a toujours le dernier mot sur l'IA. */
    @Transactional
    public TransactionDto corrigerCategorie(Long utilisateurId, Long transactionId, Categorie categorie) {
        Transaction t = transactions.trouverPourUtilisateur(transactionId, utilisateurId)
                .orElseThrow(() -> ApiException.introuvable("Operation"));
        t.classer(categorie, Transaction.SourceCategorie.MANUELLE, null, null);
        return TransactionDto.de(t);
    }

    private Utilisateur client(Long utilisateurId) {
        return utilisateurs.findById(utilisateurId).orElseThrow(() -> ApiException.introuvable("Utilisateur"));
    }
}
