package tn.esprit.banqueia.ia;

/**
 * Abstraction du fournisseur de LLM. Le reste de l'application ne connait pas Gemini :
 * on peut changer de fournisseur (OpenAI, Claude, modele local...) en ecrivant une autre implementation.
 */
public interface LlmClient {

    /**
     * Envoie un prompt systeme + un message et renvoie le texte brut produit par le modele (JSON attendu).
     *
     * @throws IaException en cas de cle absente, delai depasse, quota atteint, etc.
     */
    String generer(String promptSysteme, String message);

    boolean estConfigure();

    String nomModele();
}
