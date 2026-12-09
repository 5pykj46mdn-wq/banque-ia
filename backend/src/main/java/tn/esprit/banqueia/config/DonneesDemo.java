package tn.esprit.banqueia.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.banqueia.compte.Compte;
import tn.esprit.banqueia.compte.CompteRepository;
import tn.esprit.banqueia.transaction.ClassificateurRegles;
import tn.esprit.banqueia.transaction.Transaction;
import tn.esprit.banqueia.transaction.TransactionRepository;
import tn.esprit.banqueia.utilisateur.Role;
import tn.esprit.banqueia.utilisateur.Utilisateur;
import tn.esprit.banqueia.utilisateur.UtilisateurRepository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

/**
 * Cree un client de demonstration (donnees FICTIVES) au premier demarrage.
 * Connexion : demo@banque-ia.tn / Demo2026!
 * Les deux mois precedents sont deja classes (par les regles) ; le mois en cours ne l'est pas,
 * pour montrer la categorisation par l'IA pendant la demo.
 */
@Component
public class DonneesDemo implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DonneesDemo.class);
    public static final String EMAIL_DEMO = "demo@banque-ia.tn";

    private final AppProperties props;
    private final UtilisateurRepository utilisateurs;
    private final CompteRepository comptes;
    private final TransactionRepository transactions;
    private final PasswordEncoder encodeur;
    private final ClassificateurRegles regles;

    public DonneesDemo(AppProperties props, UtilisateurRepository utilisateurs, CompteRepository comptes,
                       TransactionRepository transactions, PasswordEncoder encodeur, ClassificateurRegles regles) {
        this.props = props;
        this.utilisateurs = utilisateurs;
        this.comptes = comptes;
        this.transactions = transactions;
        this.encodeur = encodeur;
        this.regles = regles;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (!props.donneesDemo() || utilisateurs.existsByEmailIgnoreCase(EMAIL_DEMO)) {
            return;
        }
        Utilisateur client = utilisateurs.save(new Utilisateur("Ben Salah", "Amira", EMAIL_DEMO,
                encodeur.encode("Demo2026!"), Role.CLIENT));
        Compte courant = comptes.save(new Compte("TN5910006035183598478831", "Compte courant",
                Compte.Type.COURANT, new BigDecimal("2450.750"), client));
        Compte epargne = comptes.save(new Compte("TN5910006035183598470042", "Compte epargne",
                Compte.Type.EPARGNE, new BigDecimal("8200.000"), client));

        YearMonth ce = YearMonth.now();
        List<Transaction> liste = new ArrayList<>();
        for (int decalage = 2; decalage >= 0; decalage--) {
            YearMonth m = ce.minusMonths(decalage);
            // Le mois precedent depense un peu moins : le bilan IA aura une evolution a commenter.
            double facteur = decalage == 1 ? 0.85 : 1.0;
            liste.addAll(mois(courant, m, facteur));
            liste.add(new Transaction(epargne, jour(m, 2), "VIREMENT EPARGNE MENSUEL", new BigDecimal("300.000")));
        }
        liste.removeIf(t -> t.getDateOperation().isAfter(LocalDate.now()));
        for (Transaction t : liste) {
            boolean moisEnCours = YearMonth.from(t.getDateOperation()).equals(ce);
            if (!moisEnCours) {
                t.classer(regles.classer(t.getLibelle(), t.getMontant()), Transaction.SourceCategorie.REGLES, null, null);
            }
        }
        transactions.saveAll(liste);
        log.info("Donnees de demo creees : {} / Demo2026! ({} operations)", EMAIL_DEMO, liste.size());
    }

    private List<Transaction> mois(Compte c, YearMonth m, double f) {
        List<Transaction> l = new ArrayList<>();
        l.add(op(c, m, 1, "VIR SALAIRE ACME SARL - AMIRA BEN SALAH", 2850.000, 1));
        l.add(op(c, m, 2, "VIREMENT EPARGNE MENSUEL", -300.000, 1));
        l.add(op(c, m, 3, "LOYER APPARTEMENT ENNASR", -750.000, 1));
        l.add(op(c, m, 4, "CB CARREFOUR LA MARSA", -186.420, f));
        l.add(op(c, m, 5, "STEG FACTURE ELEC ET GAZ", -94.300, 1));
        l.add(op(c, m, 6, "CB AGIL STATION ARIANA", -80.000, f));
        l.add(op(c, m, 7, "OOREDOO RECHARGE 55123456", -30.000, 1));
        l.add(op(c, m, 8, "CB CAFE LE SAF SAF", -18.500, f));
        l.add(op(c, m, 9, "NETFLIX.COM", -38.000, 1));
        l.add(op(c, m, 10, "CB MONOPRIX MENZAH 6", -97.650, f));
        l.add(op(c, m, 11, "PHARMACIE CENTRALE ARIANA", -42.800, f));
        l.add(op(c, m, 12, "BOLT TRIP TUNIS", -14.200, f));
        l.add(op(c, m, 13, "RETRAIT DAB ATTIJARI", -200.000, 1));
        l.add(op(c, m, 14, "SONEDE FACTURE EAU", -28.750, 1));
        l.add(op(c, m, 15, "CB ZARA TUNISIA MALL", -159.000, f));
        l.add(op(c, m, 16, "CB RESTAURANT DAR EL JELD", -112.000, f));
        l.add(op(c, m, 18, "PATHE TUNIS CITY", -24.000, f));
        l.add(op(c, m, 20, "CB GEANT TUNIS CITY", -143.900, f));
        l.add(op(c, m, 22, "VIR RECU DE SAMI TRABELSI", 120.000, 1));
        l.add(op(c, m, 24, "LIBRAIRIE AL KITAB", -36.500, f));
        l.add(op(c, m, 26, "CB BAGUETTE ET BAGUETTE", -22.400, f));
        return l;
    }

    private static Transaction op(Compte c, YearMonth m, int jour, String libelle, double montant, double facteur) {
        BigDecimal valeur = BigDecimal.valueOf(montant * facteur).setScale(3, java.math.RoundingMode.HALF_UP);
        return new Transaction(c, jour(m, jour), libelle, valeur);
    }

    private static LocalDate jour(YearMonth m, int jour) {
        return m.atDay(Math.min(jour, m.lengthOfMonth()));
    }
}
