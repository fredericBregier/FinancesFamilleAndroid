package org.famille.finances.metier.usecase;

import org.famille.finances.metier.dto.Compte;
import org.famille.finances.metier.dto.LigneProjectionMensuelle;
import org.famille.finances.metier.dto.OperationAffichage;
import org.famille.finances.metier.dto.Perequation;
import org.famille.finances.metier.dto.PointProjectionMensuel;
import org.famille.finances.metier.dto.TypeTransaction;
import org.famille.finances.metier.outils.GestionEuros;
import org.famille.finances.metier.proxy.MetierInterface;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;

public class ServiceProjection {

    private final CalculParMois calculParMois;
    private final MetierInterface metierInterface;
    private final CalculDeltaAjustement calculDeltaAjustement;

    public ServiceProjection(final CalculParMois calculParMois,
                             final MetierInterface metierInterface,
                             final CalculDeltaAjustement calculDeltaAjustement) {
        this.calculParMois = Objects.requireNonNull(calculParMois);
        this.metierInterface = metierInterface;
        this.calculDeltaAjustement = Objects.requireNonNull(calculDeltaAjustement);
    }

    /**
     * Calcule (en persistant les péréquations/intérêts manquants) et retourne
     * le solde au 1er de chaque mois sur [moisDebut..moisFin] pour les comptes demandés.
     *
     * @param compteIds identifiants des comptes cibles (1 ou plusieurs)
     * @param moisDebut premier mois inclus de la projection
     * @param moisFin   dernier mois inclus de la projection
     */
    public List<PointProjectionMensuel> projeterSoldesDebutMois(final Collection<Long> compteIds,
                                                                final YearMonth moisDebut,
                                                                final YearMonth moisFin) {
        Objects.requireNonNull(compteIds, "compteIds ne doit pas être null");
        Objects.requireNonNull(moisDebut, "moisDebut ne doit pas être null");
        Objects.requireNonNull(moisFin, "moisFin ne doit pas être null");

        if (moisFin.isBefore(moisDebut)) {
            throw new IllegalArgumentException("moisFin doit être >= moisDebut");
        }
        if (compteIds.isEmpty()) {
            return List.of();
        }

        final LocalDate borneDebut = moisDebut.atDay(1);
        final LocalDate borneFin = moisFin.atDay(1);
        final List<Compte> comptes = chargerComptesTries(compteIds);
        final List<PointProjectionMensuel> resultats = new ArrayList<>();

        for (final Compte compte : comptes) {
            final Optional<NavigableMap<YearMonth, CalculDeltaAjustement.EntreeCacheProjectionMois>>
                    cached =
                    calculDeltaAjustement.recupererCacheProjectionPlage(compte.id(), moisDebut,
                            moisFin);
            if (cached.isPresent()) {
                for (final Map.Entry<YearMonth, CalculDeltaAjustement.EntreeCacheProjectionMois> entry : cached.get().entrySet()) {
                    resultats.add(new PointProjectionMensuel(
                            compte.id(), compte.nom(), entry.getKey(),
                            entry.getValue().soldeDebutMois()));
                }
                continue;
            }

            // 1. Calcule et persiste une seule fois les péréquations / intérêts manquants
            calculParMois.dernierPerequation(borneFin, compte.id());

            // 2. Relit directement les péréquations calculées sur [borneDebut .. borneFin]
            final List<Perequation> perequations =
                    metierInterface.listerPerequationsPourCompte(compte.id(), borneDebut, borneFin,
                            Optional.of(Boolean.TRUE));

            final Map<YearMonth, Perequation> pereqParMois = new LinkedHashMap<>();
            for (final Perequation p : perequations) {
                final YearMonth mois = YearMonth.from(p.date());
                pereqParMois.put(mois, p);
                resultats.add(new PointProjectionMensuel(compte.id(), compte.nom(), mois,
                        p.montantReel()));
            }

            final CalculParMois.DonneesPlagePrechargees precharge =
                    calculParMois.prechargerPlage(
                            compte.id(), borneDebut, moisFin.plusMonths(1).atDay(1).minusDays(1));
            final Map<YearMonth, CalculDeltaAjustement.EntreeCacheProjectionMois> aCacher =
                    new LinkedHashMap<>();
            YearMonth courant = moisDebut;
            while (!courant.isAfter(moisFin)) {
                final Perequation pereqAvant = pereqParMois.get(courant);
                if (pereqAvant != null) {
                    final List<OperationAffichage> ops = calculParMois.genererListeOperationsMois(
                            precharge, courant.atDay(1), pereqAvant);
                    final boolean neg = aSoldeIntermediaireNegatif(compte.id(), courant, ops,
                            pereqAvant.montantReel());
                    aCacher.put(courant,
                            new CalculDeltaAjustement.EntreeCacheProjectionMois(
                                    pereqAvant.montantReel(), neg));
                }
                courant = courant.plusMonths(1);
            }
            calculDeltaAjustement.mettreEnCacheProjectionCompte(compte.id(), aCacher);
        }
        return resultats;
    }

    private List<Compte> chargerComptesTries(final Collection<Long> compteIds) {
        return metierInterface.listerComptes().stream().filter(c -> compteIds.contains(c.id()))
                .toList();
    }

    public List<LigneProjectionMensuelle> construireLignesCroisees(
            final List<PointProjectionMensuel> points, final List<Long> comptesOrdonnesIds) {
        final Map<YearMonth, Map<Long, BigDecimal>> parMois = new TreeMap<>();

        for (final PointProjectionMensuel pt : points) {
            parMois.computeIfAbsent(pt.mois(), k -> new LinkedHashMap<>())
                    .put(pt.compteId(), pt.soldeDebutMois());
        }

        final List<LigneProjectionMensuelle> lignes = new ArrayList<>(parMois.size());
        for (final Map.Entry<YearMonth, Map<Long, BigDecimal>> entry : parMois.entrySet()) {
            final YearMonth mois = entry.getKey();
            final Map<Long, BigDecimal> mapComptes = entry.getValue();

            BigDecimal somme = BigDecimal.ZERO;
            for (final Long compteId : comptesOrdonnesIds) {
                somme = somme.add(mapComptes.getOrDefault(compteId, BigDecimal.ZERO));
            }
            lignes.add(new LigneProjectionMensuelle(mois, mapComptes,
                    GestionEuros.arrondirEuros(somme)));
        }
        return lignes;
    }


    public Map<YearMonth, Set<Long>> detecterPassagesNegatifsMensuels(
            final Collection<Long> compteIds,
            final YearMonth moisDebut,
            final YearMonth moisFin) {
        Objects.requireNonNull(compteIds, "compteIds ne doit pas être null");
        Objects.requireNonNull(moisDebut, "moisDebut ne doit pas être null");
        Objects.requireNonNull(moisFin, "moisFin ne doit pas être null");
        if (compteIds.isEmpty() || moisFin.isBefore(moisDebut)) {
            return Map.of();
        }

        final LocalDate borneDebut = moisDebut.atDay(1);
        final LocalDate borneFin = moisFin.atDay(1);
        final List<Compte> comptes = chargerComptesTries(compteIds);
        final Map<YearMonth, Set<Long>> passagesParMois = new TreeMap<>();

        for (final Compte compte : comptes) {
            final Optional<NavigableMap<YearMonth, CalculDeltaAjustement.EntreeCacheProjectionMois>>
                    cached =
                    calculDeltaAjustement.recupererCacheProjectionPlage(compte.id(), moisDebut,
                            moisFin);
            if (cached.isPresent()) {
                for (final Map.Entry<YearMonth, CalculDeltaAjustement.EntreeCacheProjectionMois> entry : cached.get().entrySet()) {
                    if (entry.getValue().passageNegatif()) {
                        passagesParMois.computeIfAbsent(entry.getKey(), k -> new HashSet<>())
                                .add(compte.id());
                    }
                }
                continue;
            }

            final List<Perequation> perequations =
                    metierInterface.listerPerequationsPourCompte(compte.id(), borneDebut, borneFin,
                            Optional.of(Boolean.TRUE));
            final Map<YearMonth, Perequation> pereqParMois = new LinkedHashMap<>();
            for (final Perequation p : perequations) {
                pereqParMois.put(YearMonth.from(p.date()), p);
            }

            final Map<YearMonth, CalculDeltaAjustement.EntreeCacheProjectionMois> aCacher =
                    new LinkedHashMap<>();
            YearMonth courant = moisDebut;
            while (!courant.isAfter(moisFin)) {
                final Perequation pereqAvant = pereqParMois.get(courant);
                if (pereqAvant != null) {
                    final List<OperationAffichage> ops = calculParMois.genererListeOperationsMois(
                            compte.id(), courant.atDay(1), pereqAvant);
                    final boolean neg = aSoldeIntermediaireNegatif(compte.id(), courant, ops,
                            pereqAvant.montantReel());
                    aCacher.put(courant,
                            new CalculDeltaAjustement.EntreeCacheProjectionMois(
                                    pereqAvant.montantReel(), neg));
                    if (neg) {
                        passagesParMois.computeIfAbsent(courant, k -> new HashSet<>())
                                .add(compte.id());
                    }
                }
                courant = courant.plusMonths(1);
            }
            calculDeltaAjustement.mettreEnCacheProjectionCompte(compte.id(), aCacher);
        }
        return passagesParMois;
    }

    private boolean aSoldeIntermediaireNegatif(final long compteId,
                                               final YearMonth mois,
                                               final List<OperationAffichage> ops,
                                               final BigDecimal soldeInitial) {
        final LocalDate debutMois = mois.atDay(1);
        BigDecimal running = soldeInitial != null ? soldeInitial : BigDecimal.ZERO;
        for (final OperationAffichage op : ops) {
            if (op.id() == CalculParMois.PEREQUATION_SOLDE_AVANT_DATE) {
                continue;
            }
            if (op.date() != null && op.date().isBefore(debutMois)) {
                continue;
            }
            final BigDecimal montant = op.montant() != null ? op.montant() : BigDecimal.ZERO;
            if (op.typeTransaction() == TypeTransaction.RECETTE
                    || op.typeTransaction() == TypeTransaction.INTERET) {
                running = running.add(montant);
            } else if (op.typeTransaction() == TypeTransaction.DEPENSE) {
                running = running.subtract(montant);
            } else if (op.typeTransaction() == TypeTransaction.PEREQUATION) {
                running = montant;
            }
            if (GestionEuros.arrondirEuros(running).compareTo(BigDecimal.ZERO) < 0) {
                return true;
            }
        }
        return false;
    }

    public List<LigneProjectionMensuelle> construireLignesCroisees(
            final List<PointProjectionMensuel> points,
            final List<Long> comptesOrdonnesIds,
            final Map<YearMonth, Set<Long>> passagesNegatifsParMois) {
        final Map<YearMonth, Map<Long, BigDecimal>> parMois = new TreeMap<>();
        for (final PointProjectionMensuel pt : points) {
            parMois.computeIfAbsent(pt.mois(), k -> new LinkedHashMap<>())
                    .put(pt.compteId(), pt.soldeDebutMois());
        }
        final List<LigneProjectionMensuelle> lignes = new ArrayList<>(parMois.size());
        for (final Map.Entry<YearMonth, Map<Long, BigDecimal>> entry : parMois.entrySet()) {
            final YearMonth mois = entry.getKey();
            final Map<Long, BigDecimal> mapComptes = entry.getValue();
            final Set<Long> passagesMois = passagesNegatifsParMois != null
                    ? passagesNegatifsParMois.getOrDefault(mois, Set.of())
                    : Set.of();
            BigDecimal somme = BigDecimal.ZERO;
            final Set<Long> actifs = new HashSet<>();
            boolean globalNeg = false;
            for (final Long compteId : comptesOrdonnesIds) {
                somme = somme.add(mapComptes.getOrDefault(compteId, BigDecimal.ZERO));
                if (passagesMois.contains(compteId)) {
                    actifs.add(compteId);
                    globalNeg = true;
                }
            }
            lignes.add(new LigneProjectionMensuelle(
                    mois, mapComptes, GestionEuros.arrondirEuros(somme), Set.copyOf(actifs),
                    globalNeg));
        }
        return lignes;
    }

    public List<LigneProjectionMensuelle> construireLignesCroiseesAnnuelles(
            final List<PointProjectionMensuel> pointsAnnuels,
            final List<Long> comptesOrdonnesIds,
            final Map<YearMonth, Set<Long>> passagesNegatifsMensuels) {
        final List<LigneProjectionMensuelle> base =
                construireLignesCroisees(pointsAnnuels, comptesOrdonnesIds, Map.of());
        if (passagesNegatifsMensuels == null || passagesNegatifsMensuels.isEmpty()) {
            return base;
        }
        final Map<Integer, Set<Long>> parAnnee = new LinkedHashMap<>();
        for (final Map.Entry<YearMonth, Set<Long>> entry : passagesNegatifsMensuels.entrySet()) {
            parAnnee.computeIfAbsent(entry.getKey().getYear(), k -> new HashSet<>())
                    .addAll(entry.getValue());
        }
        final List<LigneProjectionMensuelle> out = new ArrayList<>(base.size());
        for (final LigneProjectionMensuelle ligne : base) {
            final Set<Long> actifsAnnee = parAnnee.getOrDefault(ligne.mois().getYear(), Set.of());
            final Set<Long> actifs = new HashSet<>();
            boolean globalNeg = false;
            for (final Long compteId : comptesOrdonnesIds) {
                if (actifsAnnee.contains(compteId)) {
                    actifs.add(compteId);
                    globalNeg = true;
                }
            }
            out.add(new LigneProjectionMensuelle(
                    ligne.mois(), ligne.soldesParCompte(), ligne.soldeGlobal(), Set.copyOf(actifs),
                    globalNeg));
        }
        return out;
    }
}