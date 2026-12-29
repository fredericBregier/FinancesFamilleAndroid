package org.famille.finances.metier.usecase;

import org.famille.finances.metier.dto.Compte;
import org.famille.finances.metier.dto.Perequation;
import org.famille.finances.metier.dto.PointProjectionMensuel;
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
import java.util.NavigableMap;
import java.util.Optional;
import java.util.TreeMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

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
        final NavigableMap<YearMonth, CalculDeltaAjustement.EntreeCacheProjectionMois> map = new TreeMap<>();
        map.put(m1, new CalculDeltaAjustement.EntreeCacheProjectionMois(new BigDecimal("1234.56"), false));

        when(metierInterface.listerComptes()).thenReturn(List.of(c1));
        when(calculDeltaAjustement.recupererCacheProjectionPlage(1L, m1, m1))
                .thenReturn(Optional.of(map));

        final List<PointProjectionMensuel> res =
                service.projeterSoldesDebutMois(List.of(1L), m1, m1);

        assertThat(res).hasSize(1);
        assertThat(res.get(0).soldeDebutMois()).isEqualByComparingTo("1234.56");
    }
}
