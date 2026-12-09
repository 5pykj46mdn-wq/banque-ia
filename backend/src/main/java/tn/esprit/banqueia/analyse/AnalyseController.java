package tn.esprit.banqueia.analyse;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.banqueia.securite.UtilisateurConnecte;

import java.time.YearMonth;

@RestController
@RequestMapping("/api/analyse")
public class AnalyseController {

    private final AnalyseService service;

    public AnalyseController(AnalyseService service) {
        this.service = service;
    }

    /**
     * GET /api/analyse/mensuelle?mois=2026-11&ia=true
     * ia=false renvoie seulement les statistiques (affichage rapide, sans appel au LLM).
     */
    @GetMapping("/mensuelle")
    public AnalyseService.BilanMensuel mensuelle(@AuthenticationPrincipal UtilisateurConnecte moi,
                                                 @RequestParam(required = false) YearMonth mois,
                                                 @RequestParam(defaultValue = "false") boolean ia) {
        return service.bilan(moi.id(), mois == null ? YearMonth.now() : mois, ia);
    }
}
