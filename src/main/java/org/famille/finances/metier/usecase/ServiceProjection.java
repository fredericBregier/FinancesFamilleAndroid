package org.famille.finances.metier.usecase;

import org.famille.finances.metier.dto.Compte;
import org.famille.finances.metier.dto.LigneProjectionMensuelle;
import org.famille.finances.metier.dto.Perequation;
import org.famille.finances.metier.dto.PointProjectionMensuel;
import org.famille.finances.metier.outils.GestionEuros;
import org.famille.finances.metier.proxy.MetierInterface;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;

public class ServiceProjection {

    private final CalculParMois calculParMois;
    private final MetierInterface metierInterface;

    public ServiceProjection(final CalculParMois calculParMois,
                             final MetierInterface metierInterface) {
        this.calculParMois = Objects.requireNonNull(calculParMois);
        this.metierInterface = metierInterface;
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
            // 1. Calcule et persiste une seule fois les péréquations / intérêts manquants
            calculParMois.dernierPerequation(borneFin, compte.id());

            // 2. Relit directement les péréquations calculées sur [borneDebut .. borneFin]
            final List<Perequation> perequations =
                    metierInterface.listerPerequationsPourCompte(compte.id(), borneDebut, borneFin,
                            Optional.of(Boolean.TRUE));

            for (final Perequation p : perequations) {
                final YearMonth mois = YearMonth.from(p.date());
                resultats.add(new PointProjectionMensuel(compte.id(), compte.nom(), mois,
                        p.montantReel()));
            }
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

    public List<PointProjectionMensuel> trierPoints(final List<PointProjectionMensuel> points) {
        final List<PointProjectionMensuel> tries = new ArrayList<>(points);
        tries.sort((a, b) -> {
            final int cmpMois = a.mois().compareTo(b.mois());
            if (cmpMois != 0) {
                return cmpMois;
            }
            return a.nomCompte().compareToIgnoreCase(b.nomCompte());
        });
        return tries;
    }
}