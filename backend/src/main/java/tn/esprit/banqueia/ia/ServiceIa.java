package tn.esprit.banqueia.ia;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import tn.esprit.banqueia.ia.CataloguePrompts.Prompt;

/**
 * Point d'entree unique vers le LLM pour tous les modules :
 * appel -> validation de la sortie -> (une correction si invalide) -> journalisation.
 */
@Service
public class ServiceIa {

    private static final Logger log = LoggerFactory.getLogger(ServiceIa.class);

    private static final String RAPPEL_FORMAT =
            "\n\nATTENTION : ta reponse precedente n'etait pas un JSON valide au format demande. "
                    + "Reponds uniquement avec le JSON attendu, sans texte autour.";

    private final LlmClient llm;
    private final ValidateurReponseIa validateur;
    private final AppelIaRepository journal;

    public ServiceIa(LlmClient llm, ValidateurReponseIa validateur, AppelIaRepository journal) {
        this.llm = llm;
        this.validateur = validateur;
        this.journal = journal;
    }

    public boolean estDisponible() {
        return llm.estConfigure();
    }

    public String nomModele() {
        return llm.nomModele();
    }

    /**
     * @param fonctionnalite nom court pour le journal (ex. "categorisation")
     * @param prompt         prompt systeme versionne
     * @param message        donnees deja ANONYMISEES envoyees au modele
     * @param type           record Java attendu en sortie (avec contraintes de validation)
     */
    public <T> T executer(Long utilisateurId, String fonctionnalite, Prompt prompt, String message, Class<T> type) {
        long debut = System.currentTimeMillis();
        try {
            T resultat;
            try {
                resultat = validateur.valider(llm.generer(prompt.texte(), message), type);
            } catch (IaException e) {
                if (e.getType() != IaException.Type.REPONSE_INVALIDE) {
                    throw e;
                }
                log.info("Sortie IA invalide pour {} ({}), nouvelle tentative", fonctionnalite, e.getMessage());
                resultat = validateur.valider(llm.generer(prompt.texte(), message + RAPPEL_FORMAT), type);
            }
            tracer(utilisateurId, fonctionnalite, prompt, debut, AppelIa.Statut.SUCCES, null);
            return resultat;
        } catch (IaException e) {
            AppelIa.Statut statut = e.getType() == IaException.Type.REPONSE_INVALIDE
                    ? AppelIa.Statut.REPONSE_INVALIDE : AppelIa.Statut.ERREUR;
            tracer(utilisateurId, fonctionnalite, prompt, debut, statut, e.getType().name());
            throw e;
        }
    }

    private void tracer(Long utilisateurId, String fonctionnalite, Prompt prompt, long debut,
                        AppelIa.Statut statut, String typeErreur) {
        try {
            journal.save(new AppelIa(utilisateurId, fonctionnalite, llm.nomModele(), prompt.version(),
                    System.currentTimeMillis() - debut, statut, typeErreur));
        } catch (RuntimeException e) {
            log.warn("Impossible d'enregistrer l'appel IA dans le journal", e);
        }
    }
}
