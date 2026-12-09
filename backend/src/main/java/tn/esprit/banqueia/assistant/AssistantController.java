package tn.esprit.banqueia.assistant;

import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.banqueia.securite.UtilisateurConnecte;

@RestController
@RequestMapping("/api/assistant")
public class AssistantController {

    private final AssistantService service;

    public AssistantController(AssistantService service) {
        this.service = service;
    }

    @PostMapping("/message")
    public AssistantService.Reponse message(@AuthenticationPrincipal UtilisateurConnecte moi,
                                            @Valid @RequestBody AssistantService.Question question) {
        return service.repondre(moi.id(), question);
    }
}
