package org.famille.finances.metier.usecase;

import org.famille.finances.configuration.ConfigurationFinancesService;
import org.famille.finances.metier.dto.Compte;
import org.famille.finances.metier.dto.Operation;
import org.famille.finances.metier.dto.OperationAffichage;
import org.famille.finances.metier.dto.Perequation;
import org.famille.finances.metier.dto.TypeTransaction;
import org.famille.finances.metier.outils.GestionEuros;
import org.famille.finances.metier.proxy.JfxMetierInterface;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import static org.famille.finances.application.transverse.OutilsJfx.ID_EMPTY;

public class CalculParMois {
    public static final int PEREQUATION_SOLDE_AVANT_DATE = -10;
    public static final String AUTOMATIQUE = "automatique";
    public static final String SOLDE_DE_DEBUT_DE_MOIS = "Solde de début de mois";
    public static final String PEREQUATION_FICTIF = "Péréquation fictive";
    public static final String INTERETS = "Intérêts de la quinzaine";
    private static final Logger LOG = LoggerFactory.getLogger(CalculParMois.class);
    private final Interet interet;
    private final JfxMetierInterface jfxMetierInterface;

    CalculParMois(final Interet interet, final JfxMetierInterface jfxMetierInterface) {
        this.interet = interet;
        this.jfxMetierInterface = jfxMetierInterface;
    }

    public Perequation dernierPerequation(final LocalDate dateLimite, final long idCompte) {
        LOG.debug("dernierPerequation {} {}", dateLimite, idCompte);
        final Compte compte = getCompte(idCompte);
        final LocalDate dateDebut = dateLimite.withDayOfMonth(1);
        // récupération du dernier Perequation avant cette date
        final Optional<Perequation> dernierExistant =
                jfxMetierInterface.dernierPerequationAvantDate(idCompte, dateDebut,
                        Optional.empty());
        final Perequation dernierPerequation;
        if (dernierExistant.isPresent()) {
            dernierPerequation =
                    creerPerequationsRetourneLeDernier(compte, dateDebut, dernierExistant.get());
        } else {
            final Perequation fakePerequation =
                    new Perequation(ID_EMPTY, compte.id(), compte.dateDebut(),
                            compte.balance_initial(), PEREQUATION_FICTIF,
                            TypeTransaction.PEREQUATION, true);
            dernierPerequation =
                    creerPerequationsRetourneLeDernier(compte, dateDebut, fakePerequation);
        }
        // retourne le dernier Perequation dans le mois précédent la date
        LOG.debug("dernierPerequation FIN {} {} {}\n\n", dateLimite, idCompte,
                dernierPerequation);
        return dernierPerequation;
    }

    Compte getCompte(final long idCompte) {
        final Optional<Compte> compteOpt = jfxMetierInterface.recupererCompte(idCompte);
        if (compteOpt.isEmpty()) {
            throw new IllegalArgumentException("Compte n'existe pas: " + idCompte);
        }
        return compteOpt.get();
    }

    // la date est en début d'un mois (1er) et dernier Perequation avant ou égal à ce jour (donc
    // mois avant ou même jour)
    Perequation creerPerequationsRetourneLeDernier(final Compte compte, final LocalDate dateLimite,
                                                   final Perequation dernier) {
        Perequation dernierPerequation = dernier;
        LocalDate dateDebut = dernier.date();
        // => Perequation est trop ancien => il faut créer les Perequations
        // intermédiaires ainsi que les intérêts
        if (dateDebut.isBefore(dateLimite)) {
            // Suppression des Perequations et Interets à compter de cette date
            jfxMetierInterface.supprimerInteretsEtPerequationsDuLendemain(compte.id(), dateDebut);
        }
        while (dateDebut.isBefore(dateLimite)) {
            final LocalDate dateMoisPerequation = dateDebut.plusMonths(1).withDayOfMonth(1);
            final BigDecimal solde =
                    calculSoldeAvantDate(compte, dateMoisPerequation, dernierPerequation);
            dernierPerequation = jfxMetierInterface.creerPerequationOuInteret(
                    new Perequation(ID_EMPTY, compte.id(), dateMoisPerequation, solde, AUTOMATIQUE,
                            TypeTransaction.PEREQUATION, true));
            dateDebut = dateMoisPerequation;
        }
        // le dernier Perequation
        return dernierPerequation;
    }

    BigDecimal calculSoldeAvantDate(final Compte compte, final LocalDate dateLimite,
                                    final Perequation perequation) {
        LOG.debug("calculSoldeAvantDate {} {} {}", compte, dateLimite, perequation);
        // récupération de l'ensemble des opérations valides entre cet perequation et avant cette
        // date
        final LocalDate perequationDate = perequation.date();
        BigDecimal balanceCompte = perequation.montant_reel();
        balanceCompte =
                genererListeOperationsMois(compte, perequationDate, dateLimite, balanceCompte,
                        null);
        return GestionEuros.arrondirEuros(balanceCompte);
    }

    BigDecimal genererListeOperationsMois(final Compte compte, final LocalDate dateDebut,
                                          final LocalDate fin, final BigDecimal balanceCompte,
                                          final List<OperationAffichage> operationAffichages) {
        LocalDate curseur = dateDebut;
        BigDecimal balanceEnCours = balanceCompte;
        while (curseur.isBefore(fin)) {
            balanceEnCours = operationsParJourParCompte(compte, curseur, balanceEnCours,
                    operationAffichages);
            // Jour suivant
            curseur = curseur.plusDays(1);
        }
        LOG.debug("FIN genererListeOperationsMois {} {} {} {}", compte, curseur,
                balanceEnCours,
                operationAffichages);
        return balanceEnCours;
    }

    BigDecimal operationsParJourParCompte(final Compte compte, final LocalDate curseur,
                                          final BigDecimal balanceCompte,
                                          final List<OperationAffichage> operationAffichages) {
        // Recupérer l'ensemble des opérations pour la date curseur
        final List<Operation> operationsJour =
                jfxMetierInterface.recupererOperationsADate(compte.id(), curseur);
        final Optional<Perequation> perequationJour =
                jfxMetierInterface.recupererPerequationADate(compte.id(), curseur);
        BigDecimal balance = balanceCompte;
        if (perequationJour.isPresent() && !perequationJour.get().isAutomatique()) {
            // Si Perequation manuel : en premier avant les autres
            balance = transformePerequationEnOperation(operationAffichages, perequationJour.get());
        }
        if (!operationsJour.isEmpty()) {
            // Trier par Type et id
            final List<Operation> sortedOperations = operationsJour.stream()
                    .sorted(Comparator.comparing(Operation::typeTransaction)
                            .thenComparing(Operation::id)).toList();
            // Appliquer les opérations/ compte et calculer le nouveau solde du jour et
            // enregistrer la liste des opérations concernées / compte
            balance =
                    appliquerLesOperations(curseur, operationAffichages, sortedOperations, balance);
        }
        if (!compte.taux_interets().isEmpty()) {
            // Calcul des intérêts
            balance = calculDesInterets(compte, curseur, operationAffichages, balance);
        }
        return balance;
    }

    BigDecimal transformePerequationEnOperation(final List<OperationAffichage> operationAffichages,
                                                final Perequation perequationJourExistant) {
        final BigDecimal balance = perequationJourExistant.montant_reel();
        if (operationAffichages != null) {
            operationAffichages.add(perequationJourExistant.transformePerequation());
        }
        return balance;
    }

    BigDecimal appliquerLesOperations(final LocalDate curseur,
                                      final List<OperationAffichage> operationAffichages,
                                      final List<Operation> sortedOperations,
                                      final BigDecimal balance) {
        BigDecimal balanceCourante = balance;
        for (final Operation operation : sortedOperations) {
            if (operation.typeTransaction().equals(TypeTransaction.PEREQUATION)) {
                balanceCourante = operation.montant();
            } else if (operation.typeTransaction().equals(TypeTransaction.DEPENSE)) {
                balanceCourante = balanceCourante.subtract(operation.montant());
            } else {
                balanceCourante = balanceCourante.add(operation.montant());
            }
            if (operationAffichages != null) {
                operationAffichages.add(operation.transforme(curseur));
            }
        }
        return GestionEuros.arrondirEuros(balanceCourante);
    }

    BigDecimal calculDesInterets(final Compte compte, final LocalDate curseur,
                                 final List<OperationAffichage> operationAffichages,
                                 final BigDecimal balance) {
        BigDecimal balanceCourante = balance;
        if (curseur.getDayOfMonth() == Interet.PREMIERE_QUINZAINE ||
                curseur.getDayOfMonth() == Interet.DEUXIEME_QUINZAINE) {
            final Optional<Perequation> interetExistantOpt =
                    jfxMetierInterface.interetADate(compte.id(), curseur);
            final BigDecimal interets = appliquerInterets(compte, balanceCourante, curseur);
            final boolean isValideInteret = interets.compareTo(BigDecimal.ZERO) > 0;
            final Perequation interetNouveau =
                    gereNouveauOuUpdateInterets(compte, curseur, interetExistantOpt.orElse(null),
                            interets, isValideInteret);
            if (isValideInteret && interetNouveau != null) {
                balanceCourante = balanceCourante.add(interets);
                if (operationAffichages != null) {
                    operationAffichages.add(interetNouveau.transformeInteret());
                }
            }
            LOG.debug("FIN calculDesInterets {} {} {} {} {}", compte, curseur,
                    balance,
                    operationAffichages != null ? operationAffichages.size() : -1, interets);
        }
        return GestionEuros.arrondirEuros(balanceCourante);
    }

    BigDecimal appliquerInterets(final Compte compte, final BigDecimal balanceCourante,
                                 final LocalDate curseur) {
        return interet.calculInteretQuinzaine(compte, balanceCourante, curseur);
    }

    private Perequation gereNouveauOuUpdateInterets(final Compte compte, final LocalDate curseur,
                                                    final Perequation interetExistant,
                                                    final BigDecimal interets,
                                                    final boolean isValideInteret) {
        Perequation interetNouveau = null;
        if (interetExistant != null && interetExistant.montant_reel().compareTo(interets) != 0) {
            if (!isValideInteret) {
                LOG.debug("Interets invalide et différent {} {}",
                        interetExistant.montant_reel(),
                        interets);
                jfxMetierInterface.supprimerInteretsEtPerequationsDuLendemain(compte.id(), curseur);
            } else {
                LOG.debug("Interets valide mais différent: {} {}",
                        interetExistant.montant_reel(),
                        interets);
                interetNouveau = new Perequation(interetExistant.id(), interetExistant.id_compte(),
                        interetExistant.date(), interets, interetExistant.libelle(),
                        interetExistant.type(), interetExistant.isAutomatique());
                jfxMetierInterface.mettreAJourPerequationOuInteret(interetNouveau);
            }
        } else if (interetExistant == null && isValideInteret) {
            LOG.debug("Interets valide mais nouveau: {}", interets);
            interetNouveau = jfxMetierInterface.creerPerequationOuInteret(
                    new Perequation(ID_EMPTY, compte.id(), curseur, interets, INTERETS,
                            TypeTransaction.INTERET, true));
        } else {
            interetNouveau = interetExistant;
        }
        return interetNouveau;
    }

    public List<OperationAffichage> genererListeOperationsMois(final long idCompte,
                                                               final LocalDate jourDuMois,
                                                               final Perequation perequationAvant) {
        LOG.debug("genererListeOperationsMois {} {} {}", idCompte, jourDuMois,
                perequationAvant);
        final Compte compte = getCompte(idCompte);
        final List<OperationAffichage> operationsMois = new ArrayList<>();
        final BigDecimal balanceCompte = perequationAvant.montant_reel();
        final LocalDate jourSolde = perequationAvant.date();
        final OperationAffichage soldeDebutMois =
                new OperationAffichage(PEREQUATION_SOLDE_AVANT_DATE, idCompte,
                        ConfigurationFinancesService.ID_SOLDE_OPERATION, SOLDE_DE_DEBUT_DE_MOIS,
                        balanceCompte, TypeTransaction.PEREQUATION, jourSolde, true);
        operationsMois.add(soldeDebutMois);
        final LocalDate curseur = perequationAvant.date();
        final LocalDate finMois = jourDuMois.withDayOfMonth(1).plusMonths(1);
        genererListeOperationsMois(compte, curseur, finMois, balanceCompte, operationsMois);
        LOG.debug("genererListeOperationsMois FIN {} {} {} {}\n\n", idCompte, jourDuMois,
                perequationAvant, operationsMois.size());
        return operationsMois;
    }

    public List<OperationAffichage> genererListeOperationsPourNature(final long idNature,
                                                                     final LocalDate start,
                                                                     final LocalDate end) {
        if (idNature <= ConfigurationFinancesService.ID_INTERETS_OPERATION) {
            // Dans Perequation
            final List<Perequation> liste =
                    jfxMetierInterface.listerPerequationsPourNature(idNature, start, end);
            LOG.debug("Liste Perequations: {}", liste);
            if (idNature == ConfigurationFinancesService.ID_INTERETS_OPERATION) {
                return liste.stream().map(Perequation::transformeInteret).toList();
            }
            return liste.stream().map(Perequation::transformePerequation).toList();
        }

        return jfxMetierInterface.listerOperationsPourNature(idNature, start, end).stream()
                .map(op -> op.transforme(LocalDate.now(Clock.systemDefaultZone()))).toList();
    }

    public List<OperationAffichage> genererListeOperationsPourNature(final long idNature) {
        if (idNature <= ConfigurationFinancesService.ID_INTERETS_OPERATION) {
            // Dans Perequation
            final List<Perequation> liste =
                    jfxMetierInterface.listerPerequationsPourNature(idNature);
            LOG.debug("Liste Perequations: {}", liste);
            if (idNature == ConfigurationFinancesService.ID_INTERETS_OPERATION) {
                return liste.stream().map(Perequation::transformeInteret).toList();
            }
            return liste.stream().map(Perequation::transformePerequation).toList();
        }

        return jfxMetierInterface.listerOperationsPourNature(idNature).stream()
                .map(op -> op.transforme(LocalDate.now(Clock.systemDefaultZone()))).toList();
    }

}
