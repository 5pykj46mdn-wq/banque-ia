package tn.esprit.banqueia.compte;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.banqueia.compte.CompteService.CompteDto;
import tn.esprit.banqueia.securite.UtilisateurConnecte;

import java.util.List;

@RestController
@RequestMapping("/api/comptes")
public class CompteController {

    private final CompteService compteService;

    public CompteController(CompteService compteService) {
        this.compteService = compteService;
    }

    @GetMapping
    public List<CompteDto> mesComptes(@AuthenticationPrincipal UtilisateurConnecte moi) {
        return compteService.comptesDe(moi.id());
    }
}
