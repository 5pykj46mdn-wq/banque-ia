package tn.esprit.banqueia.transaction;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import tn.esprit.banqueia.securite.UtilisateurConnecte;
import tn.esprit.banqueia.transaction.TransactionService.NouvelleOperation;
import tn.esprit.banqueia.transaction.TransactionService.ResultatCreation;
import tn.esprit.banqueia.transaction.TransactionService.TransactionDto;

import java.time.YearMonth;
import java.util.Arrays;
import java.util.List;

@RestController
@RequestMapping("/api/transactions")
public class TransactionController {

    public record CategorieDto(Categorie code, String libelle) { }

    public record CorrectionCategorie(@NotNull Categorie categorie) { }

    private final TransactionService service;

    public TransactionController(TransactionService service) {
        this.service = service;
    }

    @GetMapping
    public List<TransactionDto> lister(@AuthenticationPrincipal UtilisateurConnecte moi,
                                       @RequestParam(required = false) Long compteId,
                                       @RequestParam(required = false) YearMonth mois,
                                       @RequestParam(required = false) Categorie categorie) {
        return service.lister(moi.id(), compteId, mois, categorie);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ResultatCreation creer(@AuthenticationPrincipal UtilisateurConnecte moi,
                                  @Valid @RequestBody NouvelleOperation op) {
        return service.creer(moi.id(), op);
    }

    @PostMapping("/categoriser")
    public CategorisationService.Bilan categoriser(@AuthenticationPrincipal UtilisateurConnecte moi) {
        return service.categoriserNonClassees(moi.id());
    }

    @PatchMapping("/{id}/categorie")
    public TransactionDto corriger(@AuthenticationPrincipal UtilisateurConnecte moi, @PathVariable Long id,
                                   @Valid @RequestBody CorrectionCategorie correction) {
        return service.corrigerCategorie(moi.id(), id, correction.categorie());
    }

    @GetMapping("/categories")
    public List<CategorieDto> categories() {
        return Arrays.stream(Categorie.values()).map(c -> new CategorieDto(c, c.getLibelle())).toList();
    }
}
