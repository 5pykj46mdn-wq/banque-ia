package tn.esprit.banqueia.transaction;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface TransactionRepository extends JpaRepository<Transaction, Long> {

    @Query("""
            select t from Transaction t join fetch t.compte c
            where c.proprietaire.id = :utilisateurId
              and (:compteId is null or c.id = :compteId)
              and t.dateOperation between :debut and :fin
            order by t.dateOperation desc, t.id desc
            """)
    List<Transaction> rechercher(@Param("utilisateurId") Long utilisateurId,
                                 @Param("compteId") Long compteId,
                                 @Param("debut") LocalDate debut,
                                 @Param("fin") LocalDate fin);

    @Query("""
            select t from Transaction t
            where t.compte.proprietaire.id = :utilisateurId and t.categorie is null
            order by t.dateOperation desc
            """)
    List<Transaction> nonClassees(@Param("utilisateurId") Long utilisateurId);

    @Query("select t from Transaction t where t.id = :id and t.compte.proprietaire.id = :utilisateurId")
    Optional<Transaction> trouverPourUtilisateur(@Param("id") Long id, @Param("utilisateurId") Long utilisateurId);

    List<Transaction> findTop5ByCompteProprietaireIdOrderByDateOperationDescIdDesc(Long utilisateurId);
}
