package org.famille.finances.metier.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.famille.finances.metier.dto.Compte;
import org.famille.finances.metier.dto.Operation;
import org.famille.finances.metier.dto.Perequation;
import org.famille.finances.metier.dto.ResumeAnnuelCompte;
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
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;

public class CalculDeltaAjustementTest {

    @Mock
    private Interet interet;

    @Mock
    private StatistiquesDepensesNatureService statsService;

    @Mock
    private MetierInterface metier;

    private CalculDeltaAjustement calculDelta;
    private Compte compteCourant;

    @Before
    public void setUp() {
        MockitoAnnotations.openMocks(this);
        calculDelta = new CalculDeltaAjustement(interet, statsService, metier);
        compteCourant = new Compte(
                1L,
                "Courant",
                new BigDecimal("500.00"),
                LocalDate.of(2025, 1, 1),
                TypeCompte.COURANT,
                new TreeMap<>()
        );
    }

    @Test
    public void calculerResumeAnnuelCompte_sansPerequation_retourneDeltaZero() {
        final LocalDate ref = LocalDate.of(2025, 6, 15);
        final Compte c = new Compte(1L, "Courant", new BigDecimal("100.00"),
                LocalDate.of(2025, 1, 1), TypeCompte.COURANT, new TreeMap<>());

        when(metier.recupererCompte(1L)).thenReturn(Optional.of(c));
        when(metier.dernierPerequationAvantDate(eq(1L), any(), eq(Optional.of(Boolean.FALSE))))
                .thenReturn(Optional.empty());
        when(metier.recupererOperationsADate(eq(1L), any())).thenReturn(List.of());

        final ResumeAnnuelCompte res = calculDelta.calculerResumeAnnuelCompte(1L, ref);
        assertThat(res.delta()).isEqualByComparingTo("0.00");

        calculDelta.invalideDeltaCompte(1L, LocalDate.of(2025, 1, 1));
        verify(statsService).invaliderCacheCompte(1L);
    }

    @Test
    public void cacheProjection_enregistreEtRecupere() {
        final YearMonth m1 = YearMonth.of(2025, 1);
        final CalculDeltaAjustement.EntreeCacheProjectionMois entree =
                new CalculDeltaAjustement.EntreeCacheProjectionMois(
                        new BigDecimal("500.00"), false);

        calculDelta.mettreEnCacheProjectionCompte(1L, Map.of(m1, entree));
        assertThat(calculDelta.recupererCacheProjectionPlage(1L, m1, m1)).isPresent();
    }

    @Test
    public void calculerResumeAnnuelCompte_avecRecettesDepensesEtVirement() {
        final LocalDate debutAnnee = LocalDate.of(2025, 1, 1);

        final Operation recette = new Operation(
                1L, 1L, 10L, "Salaire",
                new BigDecimal("2000.00"),
                TypeTransaction.RECETTE,
                TypeFrequence.UNIQUE, 1,
                LocalDate.of(2025, 1, 25), null, null
        );
        final Operation depense = new Operation(
                2L, 1L, 11L, "Courses",
                new BigDecimal("300.00"),
                TypeTransaction.DEPENSE,
                TypeFrequence.UNIQUE, 1,
                LocalDate.of(2025, 2, 10), null, null
        );
        final Operation virement = new Operation(
                3L, 1L, 1L, "Virement épargne",
                new BigDecimal("500.00"),
                TypeTransaction.DEPENSE,
                TypeFrequence.UNIQUE, 1,
                LocalDate.of(2025, 3, 5), null, UUID.randomUUID()
        );
        final Perequation pereq = new Perequation(
                4L, 1L, LocalDate.of(2025, 4, 1),
                new BigDecimal("1800.00"), "Ajustement",
                TypeTransaction.PEREQUATION, false
        );

        when(metier.recupererCompte(1L)).thenReturn(Optional.of(compteCourant));
        when(metier.recupererOperationsPlage(eq(1L), any(), any()))
                .thenReturn(List.of(recette, depense, virement));
        when(metier.listerPerequationsPlage(eq(1L), any(), any()))
                .thenReturn(List.of(pereq));
        when(metier.listerInteretsPlage(eq(1L), any(), any()))
                .thenReturn(List.of());
        when(interet.calculInteretQuinzaine(any(), any(), any()))
                .thenReturn(BigDecimal.ZERO);

        final ResumeAnnuelCompte resume = calculDelta.calculerResumeAnnuelCompte(1L, debutAnnee);

        assertNotNull(resume);
        assertEquals(1L, resume.compteId());
    }

    @Test
    public void invaliderTousDeltas_et_invaliderCacheProjectionCompte_neLeventPasException() {
        final YearMonth ym1 = YearMonth.of(2025, 1);
        final YearMonth ym2 = YearMonth.of(2025, 2);

        calculDelta.mettreEnCacheProjectionCompte(1L, Map.of(
                ym1,
                new CalculDeltaAjustement.EntreeCacheProjectionMois(new BigDecimal("100"), false),
                ym2,
                new CalculDeltaAjustement.EntreeCacheProjectionMois(new BigDecimal("200"), true)
        ));

        assertTrue(calculDelta.recupererCacheProjectionPlage(1L, ym1, ym2).isPresent());

        // Invalidation partielle à partir de février
        calculDelta.invaliderCacheProjectionCompte(1L, LocalDate.of(2025, 2, 1));
        assertTrue(calculDelta.recupererCacheProjectionPlage(1L, ym1, ym2).isEmpty());

        // Invalidation globale
        calculDelta.invaliderTousDeltas();
        assertTrue(calculDelta.recupererCacheProjectionPlage(1L, ym1, ym1).isEmpty());
    }

    @Test
    public void invaliderCacheProjectionCompte_quandCompteAbsent_neFaitRien() {
        calculDelta.invaliderCacheProjectionCompte(999L, LocalDate.of(2025, 1, 1));
        assertTrue(calculDelta.recupererCacheProjectionPlage(
                999L, YearMonth.of(2025, 1), YearMonth.of(2025, 12)).isEmpty());
    }
}
