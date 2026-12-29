package org.famille.finances.metier.usecase;

import org.famille.finances.metier.dto.Compte;
import org.famille.finances.metier.dto.Perequation;
import org.famille.finances.metier.dto.ResumeAnnuelCompte;
import org.famille.finances.metier.dto.TypeCompte;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class CalculDeltaAjustementTest {

    @Mock
    private StatistiquesDepensesNatureService statsService;
    @Mock
    private MetierInterface metierInterface;

    private CalculDeltaAjustement calcul;

    @Before
    public void setUp() {
        MockitoAnnotations.openMocks(this);
        calcul = new CalculDeltaAjustement(new Interet(), statsService, metierInterface);
    }

    @Test
    public void calculerResumeAnnuelCompte_sansPerequation_retourneDeltaZero() {
        final LocalDate ref = LocalDate.of(2025, 6, 15);
        final Compte c = new Compte(1L, "Courant", new BigDecimal("100.00"),
                LocalDate.of(2025, 1, 1), TypeCompte.COURANT, new TreeMap<>());

        when(metierInterface.recupererCompte(1L)).thenReturn(Optional.of(c));
        when(metierInterface.dernierPerequationAvantDate(eq(1L), any(), eq(Optional.of(Boolean.FALSE))))
                .thenReturn(Optional.empty());
        when(metierInterface.recupererOperationsADate(eq(1L), any())).thenReturn(List.of());

        final ResumeAnnuelCompte res = calcul.calculerResumeAnnuelCompte(1L, ref);
        assertThat(res.delta()).isEqualByComparingTo("0.00");

        calcul.invalideDeltaCompte(1L, LocalDate.of(2025, 1, 1));
        verify(statsService).invaliderCacheCompte(1L);
    }

    @Test
    public void cacheProjection_enregistreEtRecupere() {
        final YearMonth m1 = YearMonth.of(2025, 1);
        final var entree = new CalculDeltaAjustement.EntreeCacheProjectionMois(
                new BigDecimal("500.00"), false);

        calcul.mettreEnCacheProjectionCompte(1L, Map.of(m1, entree));
        assertThat(calcul.recupererCacheProjectionPlage(1L, m1, m1)).isPresent();
    }
}
