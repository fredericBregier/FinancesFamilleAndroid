package org.famille.finances.metier.usecase;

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
import java.util.List;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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
        final Compte compte = new Compte(compteId, "Livret", new BigDecimal("100.00"),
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
        final Operation montantNull = new Operation(4L, compteId, 2L, "Null",
                null, TypeTransaction.RECETTE, TypeFrequence.UNIQUE, 1,
                LocalDate.of(2026, 1, 3), LocalDate.of(2026, 1, 3), null);

        when(metierInterface.recupererCompte(compteId)).thenReturn(Optional.of(compte));
        when(metierInterface.dernierPerequationAvantDate(compteId, finAnnee, Optional.of(Boolean.FALSE)))
                .thenReturn(Optional.of(pManuelle));
        when(metierInterface.dernierPerequationAvantDate(compteId, debutAnnee, Optional.of(Boolean.TRUE)))
                .thenReturn(Optional.empty());
        when(metierInterface.recupererOperationsADate(eq(compteId), any(LocalDate.class)))
                .thenReturn(List.of());
        when(metierInterface.recupererOperationsADate(compteId, LocalDate.of(2026, 1, 2)))
                .thenReturn(List.of(recette));
        when(metierInterface.recupererOperationsADate(compteId, LocalDate.of(2026, 1, 3)))
                .thenReturn(List.of(depense, virementIgnore, montantNull));
        when(interet.calculInteretQuinzaine(eq(compte), any(BigDecimal.class), any(LocalDate.class)))
                .thenReturn(BigDecimal.ZERO);

        final ResumeAnnuelCompte res1 = service.calculerResumeAnnuelCompte(compteId, dateManuelle);
        final ResumeAnnuelCompte res2 = service.calculerResumeAnnuelCompte(compteId, dateManuelle);

        assertThat(res1).isSameAs(res2);
        assertThat(res1.dateReference()).isEqualTo(dateManuelle);
        assertThat(res1.recettes()).isEqualByComparingTo("40.00");
        assertThat(res1.depenses()).isEqualByComparingTo("10.00");
        verify(metierInterface, times(1)).recupererCompte(compteId);

        service.invalideDeltaCompte(compteId, dateManuelle);
        verify(stats).invaliderCacheCompte(compteId);

        service.invaliderTousDeltas();
        verify(stats).viderCache();
    }
}
