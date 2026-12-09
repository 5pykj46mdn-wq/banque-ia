package tn.esprit.banqueia.ia;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

public interface AppelIaRepository extends JpaRepository<AppelIa, Long> {

    List<AppelIa> findTop20ByUtilisateurIdOrderByDateAppelDesc(Long utilisateurId);

    /**
     * Transaction separee : l'appel est journalise meme si la transaction appelante est annulee
     * ou en lecture seule.
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    <S extends AppelIa> S save(S entity);
}
