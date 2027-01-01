package org.famille.finances.metier.usecase;

import org.famille.finances.configuration.ConfigurationFinancesService;
import org.famille.finances.metier.dto.Compte;
import org.famille.finances.metier.dto.Operation;
import org.famille.finances.metier.dto.Perequation;
import org.famille.finances.metier.dto.ResumeAnnuelCompte;
import org.famille.finances.metier.dto.TypeTransaction;
import org.famille.finances.metier.outils.GestionEuros;
import org.famille.finances.metier.proxy.MetierInterface;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.Month;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Optional;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;

public class CalculDeltaAjustement {
    private record CleDeltaAnnuel(long compteId, int annee) {
    }

    private final Map<CleDeltaAnnuel, ResumeAnnuelCompte> resultatDeltaAnnuelMap =
            new ConcurrentHashMap<>();
    private final Map<Long, NavigableMap<YearMonth, EntreeCacheProjectionMois>>
            cacheProjectionParCompte = new ConcurrentHashMap<>();
    private final MetierInterface metierInterface;
    private final Interet interet;
    private final StatistiquesDepensesNatureService statistiquesDepensesNatureService;

    public CalculDeltaAjustement(final Interet interet,
                                 final StatistiquesDepensesNatureService statistiquesDepensesNatureService,
                                 final MetierInterface metierInterface) {
        this.metierInterface = metierInterface;
        this.interet = interet;
        this.statistiquesDepensesNatureService = statistiquesDepensesNatureService;
    }

    public void invalideDeltaCompte(final long compteId, final LocalDate dateDeModification) {
        if (dateDeModification == null) {
            resultatDeltaAnnuelMap.keySet().removeIf(cle -> cle.compteId() == compteId);
        } else {
            final LocalDate limite = dateDeModification.minusDays(1);
            resultatDeltaAnnuelMap.entrySet().removeIf(
                    entry -> entry.getKey().compteId() == compteId &&
                            entry.getValue().dateReference().isAfter(limite));
        }
        statistiquesDepensesNatureService.invaliderCacheCompte(compteId);
        invaliderCacheProjectionCompte(compteId, dateDeModification);
    }

    public ResumeAnnuelCompte calculerResumeAnnuelCompte(final long compteId,
                                                         final LocalDate dateReference) {
        final int annee = dateReference.getYear();
        final CleDeltaAnnuel cle = new CleDeltaAnnuel(compteId, annee);
        final ResumeAnnuelCompte enCache = resultatDeltaAnnuelMap.get(cle);
        if (enCache != null) {
            return enCache;
        }
        final LocalDate debutAnnee = LocalDate.of(annee, Month.JANUARY, 1);
        final LocalDate finAnnee = LocalDate.of(annee, Month.DECEMBER, 31);

        final Compte compte = metierInterface.recupererCompte(compteId).orElseThrow();
        final Optional<Perequation> derniereManuelleOpt =
                metierInterface.dernierPerequationAvantDate(compteId, finAnnee,
                        Optional.of(Boolean.FALSE)).filter(p -> !p.date().isBefore(debutAnnee));

        final LocalDate dateLimite = derniereManuelleOpt.map(Perequation::date).orElse(null);
        final LocalDate dateResultat = dateLimite != null ? dateLimite : finAnnee;

        BigDecimal soldeSansPerequation = determinerSoldeDepartDebutAnnee(compte, debutAnnee);
        BigDecimal recettes = BigDecimal.ZERO;
        BigDecimal depenses = BigDecimal.ZERO;

        final List<Operation> operationsPlage =
                metierInterface.recupererOperationsPlage(compteId, debutAnnee, finAnnee);
        final Map<LocalDate, List<Operation>> operationsParJour =
                indexerOperationsParJour(operationsPlage, debutAnnee, finAnnee);

        LocalDate curseur = debutAnnee;
        while (!curseur.isAfter(finAnnee)) {
            final boolean avantDateLimite = dateLimite != null && curseur.isBefore(dateLimite);

            final List<Operation> operationsJour =
                    operationsParJour.getOrDefault(curseur, List.of());

            BigDecimal mouvementSoldeJour = BigDecimal.ZERO;
            if (!operationsJour.isEmpty()) {
                for (final Operation operation : operationsJour) {
                    if (operation.montant() == null) {
                        continue;
                    }
                    final BigDecimal montant = operation.montant();
                    final boolean ignorerBudget = estVirementNatureVirement(operation);

                    if (TypeTransaction.RECETTE.equals(operation.typeTransaction())) {
                        if (!ignorerBudget) {
                            recettes = recettes.add(montant);
                        }
                        mouvementSoldeJour = mouvementSoldeJour.add(montant);
                    } else if (TypeTransaction.DEPENSE.equals(operation.typeTransaction())) {
                        if (!ignorerBudget) {
                            depenses = depenses.add(montant);
                        }
                        mouvementSoldeJour = mouvementSoldeJour.subtract(montant);
                    }
                }
            }

            // Intérêts de quinzaine : comptés en recettes (hors virement) et dans le solde du jour
            BigDecimal interetsJour = BigDecimal.ZERO;
            if (!compte.tauxInterets().isEmpty() &&
                    (curseur.getDayOfMonth() == Interet.PREMIERE_QUINZAINE ||
                            curseur.getDayOfMonth() == Interet.DEUXIEME_QUINZAINE)) {
                final BigDecimal baseInterets =
                        avantDateLimite ? soldeSansPerequation.add(mouvementSoldeJour) :
                                soldeSansPerequation;
                final BigDecimal calcul = appliquerInterets(compte, baseInterets, curseur);
                if (calcul != null && calcul.compareTo(BigDecimal.ZERO) > 0) {
                    interetsJour = calcul;
                    recettes = recettes.add(interetsJour);
                }
            }

            if (avantDateLimite) {
                soldeSansPerequation = GestionEuros.arrondirEuros(
                        soldeSansPerequation.add(mouvementSoldeJour).add(interetsJour));
            }

            curseur = curseur.plusDays(1);
        }

        final BigDecimal delta;
        if (derniereManuelleOpt.isPresent()) {
            delta = GestionEuros.arrondirEuros(
                    derniereManuelleOpt.get().montantReel().subtract(soldeSansPerequation));
        } else {
            delta = GestionEuros.arrondirEuros(BigDecimal.ZERO);
        }

        final BigDecimal recettesArrondies = GestionEuros.arrondirEuros(recettes);
        final BigDecimal depensesArrondies = GestionEuros.arrondirEuros(depenses);

        final ResumeAnnuelCompte resumeAnnuelCompte =
                new ResumeAnnuelCompte(compteId, dateResultat, delta, recettesArrondies,
                        depensesArrondies);
        resultatDeltaAnnuelMap.put(cle, resumeAnnuelCompte);
        return resumeAnnuelCompte;
    }

    private boolean estVirementNatureVirement(final Operation operation) {
        return operation.virement() != null &&
                operation.idNature() == ConfigurationFinancesService.ID_VIREMENT_OPERATION;
    }

    private static Map<LocalDate, List<Operation>> indexerOperationsParJour(
            final List<Operation> operationsPlage, final LocalDate debutAnnee,
            final LocalDate finAnnee) {
        final Map<LocalDate, List<Operation>> parJour = new HashMap<>();
        if (operationsPlage == null || operationsPlage.isEmpty()) {
            return parJour;
        }
        LocalDate curseur = debutAnnee;
        while (!curseur.isAfter(finAnnee)) {
            for (final Operation op : operationsPlage) {
                if (op != null && op.activeACetteDate(curseur)) {
                    parJour.computeIfAbsent(curseur, t -> new ArrayList<>()).add(op);
                }
            }
            curseur = curseur.plusDays(1);
        }
        return parJour;
    }

    private BigDecimal determinerSoldeDepartDebutAnnee(final Compte compte,
                                                       final LocalDate debutAnnee) {
        final Optional<Perequation> perequationAutoOpt =
                metierInterface.dernierPerequationAvantDate(compte.id(), debutAnnee,
                        Optional.of(Boolean.TRUE));
        if (perequationAutoOpt.isPresent()) {
            return perequationAutoOpt.get().montantReel();
        }
        return compte.balanceInitial() != null ? compte.balanceInitial() : BigDecimal.ZERO;
    }

    BigDecimal appliquerInterets(final Compte compte, final BigDecimal balanceCourante,
                                 final LocalDate curseur) {
        return interet.calculInteretQuinzaine(compte, balanceCourante, curseur);
    }

    public void invaliderTousDeltas() {
        resultatDeltaAnnuelMap.clear();
        cacheProjectionParCompte.clear();
        statistiquesDepensesNatureService.viderCache();
    }

    public void invaliderCacheProjectionCompte(final long compteId,
                                               final LocalDate dateDeModification) {
        final NavigableMap<YearMonth, EntreeCacheProjectionMois> map =
                cacheProjectionParCompte.get(compteId);
        if (map == null) {
            return;
        }
        if (dateDeModification == null) {
            cacheProjectionParCompte.remove(compteId);
            return;
        }
        final YearMonth moisModif = YearMonth.from(dateDeModification);
        synchronized (map) {
            map.tailMap(moisModif, true).clear();
            if (map.isEmpty()) {
                cacheProjectionParCompte.remove(compteId);
            }
        }
    }

    public Optional<NavigableMap<YearMonth, EntreeCacheProjectionMois>> recupererCacheProjectionPlage(
            final long compteId, final YearMonth moisDebut, final YearMonth moisFin) {
        final NavigableMap<YearMonth, EntreeCacheProjectionMois> map =
                cacheProjectionParCompte.get(compteId);
        if (map == null) {
            return Optional.empty();
        }
        synchronized (map) {
            YearMonth courant = moisDebut;
            final NavigableMap<YearMonth, EntreeCacheProjectionMois> extrait = new TreeMap<>();
            while (!courant.isAfter(moisFin)) {
                final EntreeCacheProjectionMois entree = map.get(courant);
                if (entree == null) {
                    return Optional.empty();
                }
                extrait.put(courant, entree);
                courant = courant.plusMonths(1);
            }
            return Optional.of(extrait);
        }
    }

    public void mettreEnCacheProjectionCompte(final long compteId,
                                              final Map<YearMonth, EntreeCacheProjectionMois> entrees) {
        if (entrees == null || entrees.isEmpty()) {
            return;
        }
        final NavigableMap<YearMonth, EntreeCacheProjectionMois> map =
                cacheProjectionParCompte.computeIfAbsent(compteId, k -> new TreeMap<>());
        synchronized (map) {
            map.putAll(entrees);
        }
    }

    public record EntreeCacheProjectionMois(BigDecimal soldeDebutMois, boolean passageNegatif) {
    }
}
