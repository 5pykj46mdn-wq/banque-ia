package tn.esprit.banqueia.compte;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CompteRepository extends JpaRepository<Compte, Long> {

    List<Compte> findByProprietaireIdOrderByIdAsc(Long proprietaireId);

    Optional<Compte> findByIdAndProprietaireId(Long id, Long proprietaireId);
}
