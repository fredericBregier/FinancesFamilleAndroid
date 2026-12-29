package org.famille.finances.metier.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;

import org.famille.finances.configuration.ConfigurationFinancesService;
import org.famille.finances.metier.dto.Compte;
import org.famille.finances.metier.dto.Nature;
import org.famille.finances.metier.dto.OperationAffichage;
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
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

public class StatistiquesDepensesNatureServiceTest {

    @Mock
    private CalculParMois calculParMois;
    @Mock
    private MetierInterface metierInterface;

    private StatistiquesDepensesNatureService service;

    @Before
    public void setUp() {
        MockitoAnnotations.openMocks(this);
        service = new StatistiquesDepensesNatureService(calculParMois, metierInterface);
    }

    @Test
    public void calculerDepensesAnnuellesParNature_agregeEtExclutVirements() {
        final Compte c = new Compte(1L, "Courant", BigDecimal.ZERO,
                LocalDate.of(2025, 1, 1), TypeCompte.COURANT, new TreeMap<>());
        final OperationAffichage loyer = new OperationAffichage(
                1L, 1L, 10L, "Loyer", new BigDecimal("500.00"),
                TypeTransaction.DEPENSE, TypeFrequence.UNIQUE,
                LocalDate.of(2025, 1, 5), 1, LocalDate.of(2025, 1, 5), null, null);
        final OperationAffichage virement = new OperationAffichage(
                2L, 1L, ConfigurationFinancesService.ID_VIREMENT_OPERATION, "Vir",
                new BigDecimal("200.00"), TypeTransaction.DEPENSE, TypeFrequence.UNIQUE,
                LocalDate.of(2025, 1, 6), 1, LocalDate.of(2025, 1, 6), null, UUID.randomUUID());

        when(metierInterface.listerComptes()).thenReturn(List.of(c));
        when(metierInterface.listerNatures()).thenReturn(List.of(new Nature(10L, "Logement")));
        when(calculParMois.genererListeOperationsMois(anyLong(), any(), any()))
                .thenReturn(List.of(loyer, virement));

        final Map<String, BigDecimal> sansVir =
                service.calculerDepensesAnnuellesParNature(2025, c, true);
        assertThat(sansVir).containsKey("Logement");
        assertThat(sansVir.get("Logement")).isEqualByComparingTo("6000.00");

        service.viderCache();
        final Map<String, BigDecimal> avecVir =
                service.calculerDepensesAnnuellesParNature(2025, c, false);
        assertThat(avecVir).containsKey("Sans nature");
        assertThat(avecVir.get("Sans nature")).isEqualByComparingTo("2400.00");
    }
}
