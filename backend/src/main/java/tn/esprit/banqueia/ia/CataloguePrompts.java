package tn.esprit.banqueia.ia;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Les prompts systeme sont des fichiers texte versionnes dans src/main/resources/prompts/
 * (et donc dans Git) : on peut les relire, les comparer et les faire evoluer sans toucher au code.
 * La premiere ligne de chaque fichier est "# version: X".
 */
@Component
public class CataloguePrompts {

    public record Prompt(String nom, String version, String texte) { }

    public static final String CATEGORISATION = "categorisation";
    public static final String ANALYSE_MENSUELLE = "analyse-mensuelle";
    public static final String ASSISTANT = "assistant";

    private final Map<String, Prompt> cache = new ConcurrentHashMap<>();

    public Prompt get(String nom) {
        return cache.computeIfAbsent(nom, this::charger);
    }

    private Prompt charger(String nom) {
        try {
            String contenu = new ClassPathResource("prompts/" + nom + ".txt")
                    .getContentAsString(StandardCharsets.UTF_8);
            String version = "inconnue";
            String texte = contenu;
            if (contenu.startsWith("# version:")) {
                int finLigne = contenu.indexOf('\n');
                version = contenu.substring("# version:".length(), finLigne).trim();
                texte = contenu.substring(finLigne + 1);
            }
            return new Prompt(nom, version, texte.strip());
        } catch (IOException e) {
            throw new UncheckedIOException("Prompt introuvable : " + nom, e);
        }
    }
}
