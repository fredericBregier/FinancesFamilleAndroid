package org.famille.finances.metier.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.famille.finances.metier.dto.Compte;
import org.famille.finances.metier.dto.LigneProjectionMensuelle;
import org.famille.finances.metier.dto.OperationAffichage;
import org.famille.finances.metier.dto.Perequation;
import org.famille.finances.metier.dto.PointProjectionMensuel;
import org.famille.finances.metier.dto.TypeCompte;
import org.famille.finances.metier.dto.TypeFrequence;
import org.famille.finances.metier.dto.TypeTransaction;
import org.famille.finances.metier.proxy.MetierInterface;
import org.junit.Before;
import org.junit.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;

public class ServiceProjectionTest {

    @Mock
    private CalculParMois calculParMois;
    @Mock
    private MetierInterface metierInterface;
    @Mock
    private CalculDeltaAjustement calculDeltaAjustement;

    private ServiceProjection service;

    @Before
    public void setUp() {
        MockitoAnnotations.openMocks(this);
        service = new ServiceProjection(calculParMois, metierInterface, calculDeltaAjustement);
    }

    @Test
    public void projeterSoldesDebutMois_validations() {
        assertThatThrownBy(() -> service.projeterSoldesDebutMois(
                List.of(1L), YearMonth.of(2025, 3), YearMonth.of(2025, 1)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(service.projeterSoldesDebutMois(
                List.of(), YearMonth.of(2025, 1), YearMonth.of(2025, 2))).isEmpty();
    }

    @Test
    public void projeterSoldesDebutMois_utiliseCacheSiPresent() {
        final YearMonth m1 = YearMonth.of(2025, 1);
        final Compte c1 = new Compte(1L, "Courant", BigDecimal.ZERO,
                LocalDate.of(2025, 1, 1), TypeCompte.COURANT, new TreeMap<>());
        final NavigableMap<YearMonth, CalculDeltaAjustement.EntreeCacheProjectionMois> map =
                new TreeMap<>();
        map.put(m1, new CalculDeltaAjustement.EntreeCacheProjectionMois(new BigDecimal("1234.56"),
                false));

        when(metierInterface.listerComptes()).thenReturn(List.of(c1));
        when(calculDeltaAjustement.recupererCacheProjectionPlage(1L, m1, m1))
                .thenReturn(Optional.of(map));

        final List<PointProjectionMensuel> res =
                service.projeterSoldesDebutMois(List.of(1L), m1, m1);

        assertThat(res).hasSize(1);
        assertThat(res.get(0).soldeDebutMois()).isEqualByComparingTo("1234.56");
    }

    @Test
    public void projeterSoldesDebutMois_sansCache_calculeEtMetEnCache() {
        final YearMonth m1 = YearMonth.of(2025, 1);
        final YearMonth m2 = YearMonth.of(2025, 2);
        final Compte c1 = new Compte(1L, "Courant", BigDecimal.ZERO,
                LocalDate.of(2025, 1, 1), TypeCompte.COURANT, new TreeMap<>());
        final Perequation p1 =
                new Perequation(1L, 1L, m1.atDay(1), new BigDecimal("500.00"), "Solde",
                        TypeTransaction.PEREQUATION, true);
        final CalculParMois.DonneesPlagePrechargees precharge =
                mock(CalculParMois.DonneesPlagePrechargees.class);

        when(metierInterface.listerComptes()).thenReturn(List.of(c1));
        when(calculDeltaAjustement.recupererCacheProjectionPlage(1L, m1, m2)).thenReturn(
                Optional.empty());
        when(metierInterface.listerPerequationsPourCompte(1L, m1.atDay(1), m2.atDay(1),
                Optional.of(Boolean.TRUE)))
                .thenReturn(List.of(p1));
        when(calculParMois.prechargerPlage(eq(1L), eq(m1.atDay(1)), any(LocalDate.class)))
                .thenReturn(precharge);

        final OperationAffichage depense = new OperationAffichage(
                10L, 1L, 1L, "Loyer", new BigDecimal("600.00"), TypeTransaction.DEPENSE,
                TypeFrequence.UNIQUE, m1.atDay(5), 1, m1.atDay(5), null, UUID.randomUUID());
        when(calculParMois.genererListeOperationsMois(precharge, m1.atDay(1), p1))
                .thenReturn(List.of(depense));

        final List<PointProjectionMensuel> res =
                service.projeterSoldesDebutMois(List.of(1L), m1, m2);

        assertThat(res).hasSize(1);
        assertThat(res.get(0).mois()).isEqualTo(m1);
        verify(calculParMois).dernierPerequation(m2.atDay(1), 1L);
        verify(calculDeltaAjustement).mettreEnCacheProjectionCompte(eq(1L), any());
    }

    @Test
    public void detecterPassagesNegatifsMensuels_casLimites() {
        assertThat(service.detecterPassagesNegatifsMensuels(
                List.of(), YearMonth.of(2025, 1), YearMonth.of(2025, 2))).isEmpty();
        assertThat(service.detecterPassagesNegatifsMensuels(
                List.of(1L), YearMonth.of(2025, 3), YearMonth.of(2025, 1))).isEmpty();
    }

    @Test
    public void detecterPassagesNegatifsMensuels_avecCache() {
        final YearMonth m1 = YearMonth.of(2025, 1);
        final YearMonth m2 = YearMonth.of(2025, 2);
        final Compte c1 = new Compte(1L, "Courant", BigDecimal.ZERO,
                LocalDate.of(2025, 1, 1), TypeCompte.COURANT, new TreeMap<>());
        final NavigableMap<YearMonth, CalculDeltaAjustement.EntreeCacheProjectionMois> map =
                new TreeMap<>();
        map.put(m1, new CalculDeltaAjustement.EntreeCacheProjectionMois(BigDecimal.TEN, false));
        map.put(m2, new CalculDeltaAjustement.EntreeCacheProjectionMois(BigDecimal.TEN, true));

        when(metierInterface.listerComptes()).thenReturn(List.of(c1));
        when(calculDeltaAjustement.recupererCacheProjectionPlage(1L, m1, m2))
                .thenReturn(Optional.of(map));

        final Map<YearMonth, Set<Long>> res =
                service.detecterPassagesNegatifsMensuels(List.of(1L), m1, m2);
        assertThat(res).containsOnlyKeys(m2);
        assertThat(res.get(m2)).containsExactly(1L);
    }

    @Test
    public void detecterPassagesNegatifsMensuels_sansCache_couvreTypesTransactions() {
        final YearMonth m1 = YearMonth.of(2025, 1);
        final Compte c1 = new Compte(1L, "Courant", BigDecimal.ZERO,
                LocalDate.of(2025, 1, 1), TypeCompte.COURANT, new TreeMap<>());
        final Perequation p1 =
                new Perequation(1L, 1L, m1.atDay(1), new BigDecimal("100.00"), "Solde",
                        TypeTransaction.PEREQUATION, true);

        final OperationAffichage opSoldeAvant = new OperationAffichage(
                CalculParMois.PEREQUATION_SOLDE_AVANT_DATE, 1L, 1L, "Avant",
                new BigDecimal("-999.00"),
                TypeTransaction.PEREQUATION, TypeFrequence.UNIQUE, m1.atDay(1), 1, m1.atDay(1),
                null, UUID.randomUUID());
        final OperationAffichage opAncienne = new OperationAffichage(
                2L, 1L, 1L, "Old", new BigDecimal("999.00"),
                TypeTransaction.DEPENSE, TypeFrequence.UNIQUE, m1.atDay(1).minusDays(1), 1,
                m1.atDay(1).minusDays(1), null, UUID.randomUUID());
        final OperationAffichage opRecette = new OperationAffichage(
                3L, 1L, 1L, "Rec", new BigDecimal("50.00"),
                TypeTransaction.RECETTE, TypeFrequence.UNIQUE, m1.atDay(2), 1, m1.atDay(2), null,
                UUID.randomUUID());
        final OperationAffichage opInteret = new OperationAffichage(
                4L, 1L, 1L, "Int", new BigDecimal("10.00"),
                TypeTransaction.INTERET, TypeFrequence.UNIQUE, m1.atDay(3), 1, m1.atDay(3), null,
                UUID.randomUUID());
        final OperationAffichage opPereq = new OperationAffichage(
                5L, 1L, 1L, "Pereq", new BigDecimal("-5.00"),
                TypeTransaction.PEREQUATION, TypeFrequence.UNIQUE, m1.atDay(4), 1, m1.atDay(4),
                null, UUID.randomUUID());

        when(metierInterface.listerComptes()).thenReturn(List.of(c1));
        when(calculDeltaAjustement.recupererCacheProjectionPlage(1L, m1, m1)).thenReturn(
                Optional.empty());
        when(metierInterface.listerPerequationsPourCompte(1L, m1.atDay(1), m1.atDay(1),
                Optional.of(Boolean.TRUE)))
                .thenReturn(List.of(p1));
        when(calculParMois.genererListeOperationsMois(1L, m1.atDay(1), p1))
                .thenReturn(List.of(opSoldeAvant, opAncienne, opRecette, opInteret, opPereq));

        final Map<YearMonth, Set<Long>> res =
                service.detecterPassagesNegatifsMensuels(List.of(1L), m1, m1);
        assertThat(res).containsKey(m1);
        assertThat(res.get(m1)).containsExactly(1L);
    }

    @Test
    public void construireLignesCroisees_etAnnuelles() {
        final YearMonth m1 = YearMonth.of(2025, 1);
        final YearMonth m2 = YearMonth.of(2026, 1);
        final List<PointProjectionMensuel> points = List.of(
                new PointProjectionMensuel(1L, "C1", m1, new BigDecimal("100.00")),
                new PointProjectionMensuel(2L, "C2", m1, new BigDecimal("50.00")),
                new PointProjectionMensuel(1L, "C1", m2, new BigDecimal("200.00"))
        );

        final Map<YearMonth, Set<Long>> negatifs = Map.of(
                YearMonth.of(2025, 5), Set.of(2L)
        );

        final List<LigneProjectionMensuelle> mensuelles =
                service.construireLignesCroisees(points, List.of(1L, 2L), null);
        assertThat(mensuelles).hasSize(2);
        assertThat(mensuelles.get(0).soldeGlobal()).isEqualByComparingTo("150.00");
        assertThat(mensuelles.get(0).globalPassageNegatif()).isFalse();

        final List<LigneProjectionMensuelle> annuellesSansNeg =
                service.construireLignesCroiseesAnnuelles(points, List.of(1L, 2L), Map.of());
        assertThat(annuellesSansNeg).hasSize(2);
        assertThat(annuellesSansNeg.get(0).globalPassageNegatif()).isFalse();

        final List<LigneProjectionMensuelle> annuelles =
                service.construireLignesCroiseesAnnuelles(points, List.of(1L, 2L), negatifs);
        assertThat(annuelles).hasSize(2);
        assertThat(annuelles.get(0).globalPassageNegatif()).isTrue();
        assertThat(annuelles.get(0).comptesPassageNegatif()).containsExactly(2L);
        assertThat(annuelles.get(1).globalPassageNegatif()).isFalse();
    }
}
