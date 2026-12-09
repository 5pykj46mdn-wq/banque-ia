package tn.esprit.banqueia.compte;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.banqueia.commun.ApiException;

import java.math.BigDecimal;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class CompteService {

    public record CompteDto(Long id, String numero, String libelle, Compte.Type type, BigDecimal solde,
                            Compte.Statut statut) {
        public static CompteDto de(Compte c) {
            return new CompteDto(c.getId(), c.getNumero(), c.getLibelle(), c.getType(), c.getSolde(), c.getStatut());
        }
    }

    private final CompteRepository comptes;

    public CompteService(CompteRepository comptes) {
        this.comptes = comptes;
    }

    public List<CompteDto> comptesDe(Long utilisateurId) {
        return comptes.findByProprietaireIdOrderByIdAsc(utilisateurId).stream().map(CompteDto::de).toList();
    }

    /** Renvoie le compte uniquement s'il appartient a l'utilisateur (sinon 404, pour ne rien reveler). */
    public Compte compteDe(Long utilisateurId, Long compteId) {
        return comptes.findByIdAndProprietaireId(compteId, utilisateurId)
                .orElseThrow(() -> ApiException.introuvable("Compte"));
    }
}
