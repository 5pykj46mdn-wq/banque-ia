package tn.esprit.banqueia.ia;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.banqueia.securite.UtilisateurConnecte;

import java.util.List;

@RestController
@RequestMapping("/api/ia")
public class IaController {

    public record StatutIa(boolean disponible, String modele) { }

    private final ServiceIa serviceIa;
    private final AppelIaRepository journal;

    public IaController(ServiceIa serviceIa, AppelIaRepository journal) {
        this.serviceIa = serviceIa;
        this.journal = journal;
    }

    /** Indique au front-end si l'IA est configuree (pour afficher un bandeau sinon). */
    @GetMapping("/statut")
    public StatutIa statut() {
        return new StatutIa(serviceIa.estDisponible(), serviceIa.nomModele());
    }

    /** Les 20 derniers appels IA de l'utilisateur (transparence et suivi). */
    @GetMapping("/journal")
    public List<AppelIa> journal(@AuthenticationPrincipal UtilisateurConnecte moi) {
        return journal.findTop20ByUtilisateurIdOrderByDateAppelDesc(moi.id());
    }
}
