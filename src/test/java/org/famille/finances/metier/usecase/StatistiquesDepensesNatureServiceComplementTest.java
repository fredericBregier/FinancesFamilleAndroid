package org.famille.finances.metier.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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

public class StatistiquesDepensesNatureServiceComplementTest {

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
    public void tousComptes_cacheEtInvalidationParCompte() {
        final Compte c1 = new Compte(1L, "C1", BigDecimal.ZERO,
                LocalDate.of(2025, 1, 1), TypeCompte.COURANT, new TreeMap<>());
        final Compte c2 = new Compte(2L, "C2", BigDecimal.ZERO,
                LocalDate.of(2025, 1, 1), TypeCompte.COURANT, new TreeMap<>());

        final OperationAffichage recette = new OperationAffichage(
                1L, 1L, 10L, "Salaire", new BigDecimal("1000.00"),
                TypeTransaction.RECETTE, TypeFrequence.UNIQUE,
                LocalDate.of(2025, 1, 5), 1, LocalDate.of(2025, 1, 5), null, null);
        final OperationAffichage depenseSansLibelle = new OperationAffichage(
                2L, 2L, 999L, "Divers", new BigDecimal("50.00"),
                TypeTransaction.DEPENSE, TypeFrequence.UNIQUE,
                LocalDate.of(2025, 1, 6), 1, LocalDate.of(2025, 1, 6), null, null);
        final OperationAffichage depenseNulle = new OperationAffichage(
                3L, 2L, 10L, "Zero", BigDecimal.ZERO,
                TypeTransaction.DEPENSE, TypeFrequence.UNIQUE,
                LocalDate.of(2025, 1, 7), 1, LocalDate.of(2025, 1, 7), null, null);

        when(metierInterface.listerComptes()).thenReturn(List.of(c1, c2));
        when(metierInterface.listerNatures()).thenReturn(List.of(new Nature(10L, " ")));
        when(calculParMois.genererListeOperationsMois(anyLong(), any(), any()))
                .thenReturn(List.of(recette, depenseSansLibelle, depenseNulle));

        final Map<String, BigDecimal> res1 =
                service.calculerDepensesAnnuellesParNature(2025, null, true);
        assertThat(res1).containsOnlyKeys("Sans nature");
        assertThat(res1.get("Sans nature")).isEqualByComparingTo("1200.00");

        // Cache hit : pas de nouvel appel à CalculParMois
        service.calculerDepensesAnnuellesParNature(2025, null, true);
        verify(calculParMois, times(24)).genererListeOperationsMois(anyLong(), any(), any());

        // Invalidation du compte 1 évince aussi l'entrée "tous comptes"
        service.invaliderCacheCompte(1L);
        service.calculerDepensesAnnuellesParNature(2025, null, true);
        verify(calculParMois, times(48)).genererListeOperationsMois(anyLong(), any(), any());
    }
}