package org.famille.finances.metier.usecase;

import static org.famille.finances.configuration.ConfigurationFinancesService.ID_EMPTY;

import org.famille.finances.configuration.ConfigurationFinancesService;
import org.famille.finances.metier.dto.Compte;
import org.famille.finances.metier.dto.Operation;
import org.famille.finances.metier.dto.OperationAffichage;
import org.famille.finances.metier.dto.Perequation;
import org.famille.finances.metier.dto.TypeCompte;
import org.famille.finances.metier.dto.TypeFrequence;
import org.famille.finances.metier.dto.TypeTransaction;
import org.famille.finances.metier.outils.GestionEuros;
import org.famille.finances.metier.proxy.MetierInterface;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class CalculParMois {
    public static final int PEREQUATION_SOLDE_AVANT_DATE = -10;
    public static final String AUTOMATIQUE = "automatique";
    public static final String SOLDE_DE_DEBUT_DE_MOIS = "Solde de début de mois";
    public static final String PEREQUATION_FICTIF = "Péréquation fictive";
    public static final String INTERETS = "Intérêts de la quinzaine";
    private static final Comparator<Operation> COMPARATOR_OPERATIONS_JOUR =
            Comparator.comparing(Operation::typeTransaction).thenComparing(Operation::id);
    private final Interet interet;
    private final MetierInterface metierInterface;

    public CalculParMois(final Interet interet, final MetierInterface metierInterface) {
        this.interet = interet;
        this.metierInterface = metierInterface;
    }

    public Perequation dernierPerequation(final LocalDate dateLimite, final long idCompte) {
        final Compte compte = getCompte(idCompte);
        final LocalDate dateDebut = dateLimite.withDayOfMonth(1);
        // récupération du dernier Perequation avant cette date
        final Optional<Perequation> dernierExistant =
                metierInterface.dernierPerequationAvantDate(idCompte, dateDebut, Optional.empty());
        final Perequation dernierPerequation;
        if (dernierExistant.isPresent()) {
            dernierPerequation =
                    creerPerequationsRetourneLeDernier(compte, dateDebut, dernierExistant.get());
        } else {
            final Perequation fakePerequation =
                    new Perequation(ID_EMPTY, compte.id(), compte.dateDebut(),
                            compte.balanceInitial(), PEREQUATION_FICTIF,
                            TypeTransaction.PEREQUATION, true);
            dernierPerequation =
                    creerPerequationsRetourneLeDernier(compte, dateDebut, fakePerequation);
        }
        // retourne le dernier Perequation dans le mois précédent la date
        return dernierPerequation;
    }

    Compte getCompte(final long idCompte) {
        final Optional<Compte> compteOpt = metierInterface.recupererCompte(idCompte);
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
            metierInterface.supprimerInteretsEtPerequationsDuLendemain(compte.id(), dateDebut);
        }
        while (dateDebut.isBefore(dateLimite)) {
            final LocalDate dateMoisPerequation = dateDebut.plusMonths(1).withDayOfMonth(1);
            final BigDecimal solde =
                    calculSoldeAvantDate(compte, dateMoisPerequation, dernierPerequation);
            dernierPerequation = metierInterface.creerPerequationOuInteret(
                    new Perequation(ID_EMPTY, compte.id(), dateMoisPerequation, solde, AUTOMATIQUE,
                            TypeTransaction.PEREQUATION, true));
            dateDebut = dateMoisPerequation;
        }
        // le dernier Perequation
        return dernierPerequation;
    }

    BigDecimal calculSoldeAvantDate(final Compte compte, final LocalDate dateLimite,
                                    final Perequation perequation) {
        // récupération de l'ensemble des opérations valides entre cet perequation et avant cette
        // date
        final LocalDate perequationDate = perequation.date();
        BigDecimal balanceCompte = perequation.montantReel();
        balanceCompte =
                genererListeOperationsMois(compte, perequationDate, dateLimite, balanceCompte,
                        null);
        return GestionEuros.arrondirEuros(balanceCompte);
    }

    BigDecimal genererListeOperationsMois(final Compte compte, final LocalDate dateDebut,
                                          final LocalDate fin, final BigDecimal balanceCompte,
                                          final List<OperationAffichage> operationAffichages) {
        if (!dateDebut.isBefore(fin)) {
            return balanceCompte;
        }
        final LocalDate dateFinInclusive = fin.minusDays(1);
        final List<Operation> operationsPlage =
                metierInterface.recupererOperationsPlage(compte.id(), dateDebut, dateFinInclusive);
        final List<Perequation> perequationsPlage =
                metierInterface.listerPerequationsPlage(compte.id(), dateDebut, dateFinInclusive);

        final Map<LocalDate, Perequation> perequationsParDate = new HashMap<>();
        for (final Perequation p : perequationsPlage) {
            perequationsParDate.put(p.date(), p);
        }

        final Map<LocalDate, Perequation> interetsParDate = new HashMap<>();
        if (!compte.tauxInterets().isEmpty()) {
            final List<Perequation> interetsPlage =
                    metierInterface.listerInteretsPlage(compte.id(), dateDebut, dateFinInclusive);
            for (final Perequation interetRow : interetsPlage) {
                interetsParDate.put(interetRow.date(), interetRow);
            }
        }

        final Map<LocalDate, List<Operation>> opsUniquesParDate = new HashMap<>();
        final List<Operation> opsRecurrentes = new ArrayList<>();
        for (final Operation op : operationsPlage) {
            if (op.typeFrequence() == TypeFrequence.UNIQUE) {
                if (op.debut() != null) {
                    opsUniquesParDate.computeIfAbsent(op.debut(), k -> new ArrayList<>()).add(op);
                }
            } else {
                opsRecurrentes.add(op);
            }
        }

        LocalDate curseur = dateDebut;
        BigDecimal balanceEnCours = balanceCompte;
        while (curseur.isBefore(fin)) {
            final List<Operation> operationsJour = new ArrayList<>();
            final List<Operation> uniques = opsUniquesParDate.get(curseur);
            if (uniques != null) {
                operationsJour.addAll(uniques);
            }
            for (final Operation op : opsRecurrentes) {
                if (op.activeACetteDate(curseur)) {
                    operationsJour.add(op);
                }
            }
            final Optional<Perequation> perequationJour =
                    Optional.ofNullable(perequationsParDate.get(curseur));
            final Optional<Perequation> interetJour =
                    Optional.ofNullable(interetsParDate.get(curseur));
            balanceEnCours = operationsParJourParCompte(
                    compte, curseur, balanceEnCours, operationAffichages,
                    operationsJour, perequationJour, interetJour,
                    interetsParDate, perequationsParDate);
            curseur = curseur.plusDays(1);
        }
        return balanceEnCours;
    }

    BigDecimal operationsParJourParCompte(final Compte compte, final LocalDate curseur,
                                          final BigDecimal balanceCompte,
                                          final List<OperationAffichage> operationAffichages) {
        final List<Operation> operationsJour =
                metierInterface.recupererOperationsADate(compte.id(), curseur);
        final Optional<Perequation> perequationJour =
                metierInterface.recupererPerequationADate(compte.id(), curseur);
        return operationsParJourParCompte(compte, curseur, balanceCompte, operationAffichages,
                operationsJour, perequationJour, null, null, null);
    }

    private BigDecimal operationsParJourParCompte(
            final Compte compte, final LocalDate curseur,
            final BigDecimal balanceCompte,
            final List<OperationAffichage> operationAffichages,
            final List<Operation> operationsJour,
            final Optional<Perequation> perequationJour,
            final Optional<Perequation> interetJourOpt,
            final Map<LocalDate, Perequation> interetsCache,
            final Map<LocalDate, Perequation> perequationsCache) {
        BigDecimal balance = balanceCompte;
        if (perequationJour.isPresent() && !perequationJour.get().isAutomatique()) {
            // Si Perequation manuel : en premier avant les autres
            balance = transformePerequationEnOperation(operationAffichages, perequationJour.get());
        }
        if (!operationsJour.isEmpty()) {
            if (operationsJour.size() > 1) {
                operationsJour.sort(COMPARATOR_OPERATIONS_JOUR);
            }
            balance =
                    appliquerLesOperations(curseur, operationAffichages, operationsJour, balance);
        }
        if (!compte.tauxInterets().isEmpty() && !curseur.isBefore(compte.dateDebut())) {
            // Calcul des intérêts
            balance =
                    calculDesInterets(compte, curseur, operationAffichages, balance, interetJourOpt,
                            interetsCache, perequationsCache);
        }
        return balance;
    }

    BigDecimal transformePerequationEnOperation(final List<OperationAffichage> operationAffichages,
                                                final Perequation perequationJourExistant) {
        final BigDecimal balance = perequationJourExistant.montantReel();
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
        return calculDesInterets(compte, curseur, operationAffichages, balance, null, null, null);
    }

    private BigDecimal calculDesInterets(final Compte compte, final LocalDate curseur,
                                         final List<OperationAffichage> operationAffichages,
                                         final BigDecimal balance,
                                         final Optional<Perequation> interetPrechargeOpt,
                                         final Map<LocalDate, Perequation> interetsCache,
                                         final Map<LocalDate, Perequation> perequationsCache) {
        BigDecimal balanceCourante = balance;
        if (curseur.getDayOfMonth() == Interet.PREMIERE_QUINZAINE ||
                curseur.getDayOfMonth() == Interet.DEUXIEME_QUINZAINE) {
            final Optional<Perequation> interetExistantOpt =
                    interetPrechargeOpt != null
                            ? interetPrechargeOpt
                            : metierInterface.interetADate(compte.id(), curseur);
            final BigDecimal interets = appliquerInterets(compte, balanceCourante, curseur);
            final boolean isValideInteret = interets.compareTo(BigDecimal.ZERO) != 0;
            final Perequation interetNouveau =
                    gereNouveauOuUpdateInterets(compte, curseur, interetExistantOpt.orElse(null),
                            interets, isValideInteret, interetsCache, perequationsCache);
            if (isValideInteret && interetNouveau != null) {
                balanceCourante = balanceCourante.add(interets);
                if (operationAffichages != null) {
                    operationAffichages.add(interetNouveau.transformeInteret());
                }
            }
        }
        return GestionEuros.arrondirEuros(balanceCourante);
    }

    BigDecimal appliquerInterets(final Compte compte, final BigDecimal balanceCourante,
                                 final LocalDate curseur) {
        if (compte.type() == TypeCompte.EMPRUNT && balanceCourante != null &&
                balanceCourante.compareTo(BigDecimal.ZERO) >= 0) {
            return BigDecimal.ZERO.setScale(GestionEuros.SCALE_EUROS, GestionEuros.ROUNDING);
        }
        return interet.calculInteretQuinzaine(compte, balanceCourante, curseur);
    }

    private Perequation gereNouveauOuUpdateInterets(final Compte compte, final LocalDate curseur,
                                                    final Perequation interetExistant,
                                                    final BigDecimal interets,
                                                    final boolean isValideInteret,
                                                    final Map<LocalDate, Perequation> interetsCache,
                                                    final Map<LocalDate, Perequation> perequationsCache) {
        Perequation interetNouveau = null;
        if (interetExistant != null && interetExistant.montantReel().compareTo(interets) != 0) {
            if (!isValideInteret) {
                metierInterface.supprimerInteretsEtPerequationsDuLendemain(compte.id(), curseur);
                if (interetsCache != null) {
                    interetsCache.keySet().removeIf(d -> !d.isBefore(curseur.plusDays(1)));
                }
                if (perequationsCache != null) {
                    perequationsCache.keySet().removeIf(d -> !d.isBefore(curseur.plusDays(1)));
                }
            } else {
                interetNouveau = new Perequation(interetExistant.id(), interetExistant.idCompte(),
                        interetExistant.date(), interets, interetExistant.libelle(),
                        interetExistant.type(), interetExistant.isAutomatique());
                try {
                    metierInterface.mettreAJourPerequationOuInteret(interetNouveau);
                } catch (final java.util.NoSuchElementException ex) {
                    interetNouveau = metierInterface.creerPerequationOuInteret(
                            new Perequation(ID_EMPTY, compte.id(), curseur, interets,
                                    interetExistant.libelle(), interetExistant.type(),
                                    interetExistant.isAutomatique()));
                }
                if (interetsCache != null) {
                    interetsCache.put(curseur, interetNouveau);
                }
            }
        } else if (interetExistant == null && isValideInteret) {
            interetNouveau = metierInterface.creerPerequationOuInteret(
                    new Perequation(ID_EMPTY, compte.id(), curseur, interets, INTERETS,
                            TypeTransaction.INTERET, true));
            if (interetsCache != null) {
                interetsCache.put(curseur, interetNouveau);
            }
        } else {
            interetNouveau = interetExistant;
        }
        return interetNouveau;
    }

    public List<OperationAffichage> genererListeOperationsMois(final long idCompte,
                                                               final LocalDate jourDuMois,
                                                               final Perequation perequationAvant) {
        final Compte compte = getCompte(idCompte);
        final List<OperationAffichage> operationsMois = new ArrayList<>();
        final BigDecimal balanceCompte = perequationAvant.montantReel();
        final LocalDate jourSolde = perequationAvant.date();
        final OperationAffichage soldeDebutMois =
                new OperationAffichage(PEREQUATION_SOLDE_AVANT_DATE, idCompte,
                        ConfigurationFinancesService.ID_SOLDE_OPERATION, SOLDE_DE_DEBUT_DE_MOIS,
                        balanceCompte, TypeTransaction.PEREQUATION, jourSolde, true);
        operationsMois.add(soldeDebutMois);
        final LocalDate curseur = perequationAvant.date();
        final LocalDate finMois = jourDuMois.withDayOfMonth(1).plusMonths(1);
        genererListeOperationsMois(compte, curseur, finMois, balanceCompte, operationsMois);
        return operationsMois;
    }

    public DonneesPlagePrechargees prechargerPlage(final long idCompte,
                                                   final LocalDate dateDebut,
                                                   final LocalDate dateFinInclusive) {
        final Compte compte = getCompte(idCompte);
        final List<Operation> operationsPlage =
                metierInterface.recupererOperationsPlage(compte.id(), dateDebut, dateFinInclusive);
        final List<Perequation> perequationsPlage =
                metierInterface.listerPerequationsPlage(compte.id(), dateDebut, dateFinInclusive);

        final Map<LocalDate, Perequation> perequationsParDate = new HashMap<>();
        for (final Perequation p : perequationsPlage) {
            perequationsParDate.put(p.date(), p);
        }

        final Map<LocalDate, Perequation> interetsParDate = new HashMap<>();
        if (!compte.tauxInterets().isEmpty()) {
            final List<Perequation> interetsPlage =
                    metierInterface.listerInteretsPlage(compte.id(), dateDebut, dateFinInclusive);
            for (final Perequation interetRow : interetsPlage) {
                interetsParDate.put(interetRow.date(), interetRow);
            }
        }

        final Map<LocalDate, List<Operation>> opsUniquesParDate = new HashMap<>();
        final List<Operation> opsRecurrentes = new ArrayList<>();
        for (final Operation op : operationsPlage) {
            if (op.typeFrequence() == TypeFrequence.UNIQUE) {
                if (op.debut() != null) {
                    opsUniquesParDate.computeIfAbsent(op.debut(), k -> new ArrayList<>()).add(op);
                }
            } else {
                opsRecurrentes.add(op);
            }
        }

        return new DonneesPlagePrechargees(
                compte, perequationsParDate, interetsParDate, opsUniquesParDate, opsRecurrentes);
    }

    public List<OperationAffichage> genererListeOperationsMois(
            final DonneesPlagePrechargees precharge,
            final LocalDate jourDuMois,
            final Perequation perequationAvant) {
        final Compte compte = precharge.compte();
        final List<OperationAffichage> operationsMois = new ArrayList<>();
        final BigDecimal balanceCompte = perequationAvant.montantReel();
        final LocalDate jourSolde = perequationAvant.date();
        final OperationAffichage soldeDebutMois =
                new OperationAffichage(PEREQUATION_SOLDE_AVANT_DATE, compte.id(),
                        ConfigurationFinancesService.ID_SOLDE_OPERATION, SOLDE_DE_DEBUT_DE_MOIS,
                        balanceCompte, TypeTransaction.PEREQUATION, jourSolde, true);
        operationsMois.add(soldeDebutMois);

        final LocalDate fin = jourDuMois.plusMonths(1).withDayOfMonth(1);
        final List<Operation> operationsJour = new ArrayList<>();
        LocalDate curseur = jourSolde;
        BigDecimal balanceEnCours = balanceCompte;
        while (curseur.isBefore(fin)) {
            operationsJour.clear();
            final List<Operation> uniques = precharge.opsUniquesParDate().get(curseur);
            if (uniques != null) {
                operationsJour.addAll(uniques);
            }
            for (final Operation op : precharge.opsRecurrentes()) {
                if (op.activeACetteDate(curseur)) {
                    operationsJour.add(op);
                }
            }
            final Optional<Perequation> perequationJour =
                    Optional.ofNullable(precharge.perequationsParDate().get(curseur));
            final Optional<Perequation> interetJour =
                    Optional.ofNullable(precharge.interetsParDate().get(curseur));
            balanceEnCours = operationsParJourParCompte(
                    compte, curseur, balanceEnCours, operationsMois,
                    operationsJour, perequationJour, interetJour,
                    precharge.interetsParDate(), precharge.perequationsParDate());
            curseur = curseur.plusDays(1);
        }
        return operationsMois;
    }

    public record DonneesPlagePrechargees(
            Compte compte,
            Map<LocalDate, Perequation> perequationsParDate,
            Map<LocalDate, Perequation> interetsParDate,
            Map<LocalDate, List<Operation>> opsUniquesParDate,
            List<Operation> opsRecurrentes
    ) {
    }
}
