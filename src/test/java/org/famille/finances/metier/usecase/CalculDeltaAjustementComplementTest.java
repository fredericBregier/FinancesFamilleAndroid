package org.famille.finances.metier.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.famille.finances.configuration.ConfigurationFinancesService;
import org.famille.finances.metier.dto.Compte;
import org.famille.finances.metier.dto.Operation;
import org.famille.finances.metier.dto.Perequation;
import org.famille.finances.metier.dto.ResumeAnnuelCompte;
import org.famille.finances.metier.dto.TauxInteret;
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
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;

public class CalculDeltaAjustementComplementTest {

    @Mock
    private Interet interet;
    @Mock
    private StatistiquesDepensesNatureService stats;
    @Mock
    private MetierInterface metierInterface;

    private CalculDeltaAjustement service;

    @Before
    public void setUp() {
        MockitoAnnotations.openMocks(this);
        service = new CalculDeltaAjustement(interet, stats, metierInterface);
    }

    @Test
    public void calculerResumeAnnuelCompte_gereRecettesDepensesVirementsEtCache() {
        final long compteId = 1L;
        final LocalDate debutAnnee = LocalDate.of(2026, 1, 1);
        final LocalDate dateManuelle = LocalDate.of(2026, 1, 5);
        final LocalDate finAnnee = LocalDate.of(2026, 12, 31);

        final TreeMap<LocalDate, TauxInteret> taux = new TreeMap<>();
        taux.put(debutAnnee, new TauxInteret(1L, compteId, debutAnnee, new BigDecimal("3.0")));
        final Compte compte = new Compte(compteId, "Pret", new BigDecimal("100.00"),
                debutAnnee, TypeCompte.EMPRUNT, taux);

        final Perequation pManuelle = new Perequation(10L, compteId, dateManuelle,
                new BigDecimal("150.00"), "Manuel", TypeTransaction.PEREQUATION, false);

        final Operation recette = new Operation(1L, compteId, 2L, "Salaire",
                new BigDecimal("40.00"), TypeTransaction.RECETTE, TypeFrequence.UNIQUE, 1,
                LocalDate.of(2026, 1, 2), LocalDate.of(2026, 1, 2), null);
        final Operation depense = new Operation(2L, compteId, 3L, "Achat",
                new BigDecimal("10.00"), TypeTransaction.DEPENSE, TypeFrequence.UNIQUE, 1,
                LocalDate.of(2026, 1, 3), LocalDate.of(2026, 1, 3), null);
        final Operation virementIgnore = new Operation(3L, compteId,
                ConfigurationFinancesService.ID_VIREMENT_OPERATION, "Vir",
                new BigDecimal("99.00"), TypeTransaction.DEPENSE, TypeFrequence.UNIQUE, 1,
                LocalDate.of(2026, 1, 3), LocalDate.of(2026, 1, 3), UUID.randomUUID());
        final Operation virementAutreNature = new Operation(5L, compteId,
                99L, "Vir autre nature",
                new BigDecimal("25.00"), TypeTransaction.DEPENSE, TypeFrequence.UNIQUE, 1,
                LocalDate.of(2026, 1, 3), LocalDate.of(2026, 1, 3), UUID.randomUUID());
        final Operation montantNull = new Operation(4L, compteId, 2L, "Null",
                null, TypeTransaction.RECETTE, TypeFrequence.UNIQUE, 1,
                LocalDate.of(2026, 1, 3), LocalDate.of(2026, 1, 3), null);

        when(metierInterface.recupererCompte(compteId)).thenReturn(Optional.of(compte));
        when(metierInterface.dernierPerequationAvantDate(compteId, finAnnee,
                Optional.of(Boolean.FALSE)))
                .thenReturn(Optional.of(pManuelle));
        when(metierInterface.dernierPerequationAvantDate(compteId, debutAnnee,
                Optional.of(Boolean.TRUE)))
                .thenReturn(Optional.empty());
        when(metierInterface.recupererOperationsADate(eq(compteId), any(LocalDate.class)))
                .thenReturn(List.of());
        when(metierInterface.recupererOperationsADate(compteId, LocalDate.of(2026, 1, 2)))
                .thenReturn(List.of(recette));
        when(metierInterface.recupererOperationsADate(compteId, LocalDate.of(2026, 1, 3)))
                .thenReturn(List.of(depense, virementIgnore, virementAutreNature, montantNull));
        when(interet.calculInteretQuinzaine(eq(compte), any(BigDecimal.class),
                any(LocalDate.class)))
                .thenReturn(BigDecimal.ZERO);

        final ResumeAnnuelCompte res1 = service.calculerResumeAnnuelCompte(compteId, dateManuelle);
        final ResumeAnnuelCompte res2 = service.calculerResumeAnnuelCompte(compteId, dateManuelle);

        assertThat(res1).isSameAs(res2);
        assertThat(res1.dateReference()).isEqualTo(dateManuelle);
        assertThat(res1.recettes()).isEqualByComparingTo("40.00");
        assertThat(res1.depenses()).isEqualByComparingTo("35.00");
        verify(metierInterface, times(1)).recupererCompte(compteId);

        service.invalideDeltaCompte(compteId, dateManuelle);
        verify(stats).invaliderCacheCompte(compteId);

        service.invaliderTousDeltas();
        verify(stats).viderCache();
    }

    @Test
    public void calculerResumeAnnuelCompte_avecInteretsQuinzaineEtPerequationAuto() {
        final long compteId = 2L;
        final LocalDate debutAnnee = LocalDate.of(2026, 1, 1);
        final LocalDate dateManuelle = LocalDate.of(2026, 1, 10);
        final LocalDate finAnnee = LocalDate.of(2026, 12, 31);

        final TreeMap<LocalDate, TauxInteret> taux = new TreeMap<>();
        taux.put(debutAnnee, new TauxInteret(1L, compteId, debutAnnee, new BigDecimal("2.0")));
        final Compte compte = new Compte(compteId, "Emprunt", new BigDecimal("100.00"),
                debutAnnee, TypeCompte.EMPRUNT, taux);

        final Perequation pAutoDebut = new Perequation(1L, compteId, debutAnnee,
                new BigDecimal("200.00"), "Auto", TypeTransaction.PEREQUATION, true);
        final Perequation pManuelle = new Perequation(2L, compteId, dateManuelle,
                new BigDecimal("250.00"), "Manuel", TypeTransaction.PEREQUATION, false);

        when(metierInterface.recupererCompte(compteId)).thenReturn(Optional.of(compte));
        when(metierInterface.dernierPerequationAvantDate(compteId, finAnnee,
                Optional.of(Boolean.FALSE)))
                .thenReturn(Optional.of(pManuelle));
        when(metierInterface.dernierPerequationAvantDate(compteId, debutAnnee,
                Optional.of(Boolean.TRUE)))
                .thenReturn(Optional.of(pAutoDebut));
        when(metierInterface.recupererOperationsADate(eq(compteId), any(LocalDate.class)))
                .thenReturn(List.of());
        when(interet.calculInteretQuinzaine(eq(compte), any(BigDecimal.class),
                any(LocalDate.class)))
                .thenReturn(new BigDecimal("5.00"));

        final ResumeAnnuelCompte res = service.calculerResumeAnnuelCompte(compteId, dateManuelle);

        // 1 quinzaine avant dateManuelle (15 janv) + 23 quinzaines après -> 24 * 5.00 = 120.00
        assertThat(res.recettes()).isEqualByComparingTo("120.00");
        // soldeSansPerequation au 10 janv = 200 + 5 (1er janv) = 205 -> delta = 250 - 205 = 45
        assertThat(res.delta()).isEqualByComparingTo("45.00");
    }

    @Test
    public void invaliderCacheProjectionCompte_dateNull_supprimeEntree() {
        final YearMonth m1 = YearMonth.of(2026, 3);
        service.mettreEnCacheProjectionCompte(1L, Map.of(
                m1,
                new CalculDeltaAjustement.EntreeCacheProjectionMois(new BigDecimal("100.00"), false)
        ));

        service.invaliderCacheProjectionCompte(1L, null);

        assertThat(service.recupererCacheProjectionPlage(1L, m1, m1)).isEmpty();
    }

    @Test
    public void invaliderCacheProjectionCompte_videApresTailMap_supprimeMap() {
        final YearMonth m1 = YearMonth.of(2026, 5);
        service.mettreEnCacheProjectionCompte(1L, Map.of(
                m1,
                new CalculDeltaAjustement.EntreeCacheProjectionMois(new BigDecimal("100.00"), false)
        ));

        service.invaliderCacheProjectionCompte(1L, LocalDate.of(2026, 5, 1));

        assertThat(service.recupererCacheProjectionPlage(1L, m1, m1)).isEmpty();
    }

    @Test
    public void mettreEnCacheProjectionCompte_mapVideOuNull_neFaitRien() {
        final YearMonth m1 = YearMonth.of(2026, 6);

        service.mettreEnCacheProjectionCompte(1L, null);
        service.mettreEnCacheProjectionCompte(1L, Collections.emptyMap());

        assertThat(service.recupererCacheProjectionPlage(1L, m1, m1)).isEmpty();
    }

    @Test
    public void invalideDeltaCompte_dateAnterieure_neSupprimePasCacheDelta() {
        final long compteId = 3L;
        final LocalDate ref = LocalDate.of(2026, 6, 15);
        final LocalDate finAnnee = LocalDate.of(2026, 12, 31);
        final Compte compte = new Compte(compteId, "Emprunt", new BigDecimal("100.00"),
                LocalDate.of(2026, 1, 1), TypeCompte.EMPRUNT, new TreeMap<>());

        when(metierInterface.recupererCompte(compteId)).thenReturn(Optional.of(compte));
        when(metierInterface.dernierPerequationAvantDate(compteId, finAnnee,
                Optional.of(Boolean.FALSE)))
                .thenReturn(Optional.empty());
        when(metierInterface.dernierPerequationAvantDate(compteId, LocalDate.of(2026, 1, 1),
                Optional.of(Boolean.TRUE))).thenReturn(Optional.empty());
        when(metierInterface.recupererOperationsADate(eq(compteId), any(LocalDate.class)))
                .thenReturn(List.of());

        final ResumeAnnuelCompte res1 = service.calculerResumeAnnuelCompte(compteId, ref);
        // dateReference = 2026-12-31 ; dateDeModification = 2027-01-02 -> minusDays(1) = 2027-01-01
        service.invalideDeltaCompte(compteId, LocalDate.of(2027, 1, 2));
        final ResumeAnnuelCompte res2 = service.calculerResumeAnnuelCompte(compteId, ref);

        assertThat(res2).isSameAs(res1);
        verify(metierInterface, times(1)).recupererCompte(compteId);
    }
}