package org.famille.finances.metier.usecase;

import org.famille.finances.metier.dto.Compte;
import org.famille.finances.metier.dto.Operation;
import org.famille.finances.metier.dto.OperationAffichage;
import org.famille.finances.metier.dto.Perequation;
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
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.TreeMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class CalculParMoisTest {

    @Mock
    private MetierInterface metierInterface;

    private CalculParMois calculParMois;

    @Before
    public void setUp() {
        MockitoAnnotations.openMocks(this);
        calculParMois = new CalculParMois(new Interet(), metierInterface);
    }

    @Test
    public void appliquerInterets_empruntPositifRetourneZero() {
        final Compte emprunt = new Compte(1L, "Prêt", new BigDecimal("-1000.00"),
                LocalDate.of(2025, 1, 1), TypeCompte.EMPRUNT, new TreeMap<>());

        final BigDecimal res = calculParMois.appliquerInterets(
                emprunt, new BigDecimal("10.00"), LocalDate.of(2025, 1, 1));

        assertThat(res).isEqualByComparingTo("0.00");
    }

    @Test
    public void appliquerLesOperations_perequationDepenseRecette() {
        final LocalDate d = LocalDate.of(2025, 1, 5);
        final List<Operation> ops = List.of(
                new Operation(1L, 1L, 2L, "Pointage", new BigDecimal("500.00"),
                        TypeTransaction.PEREQUATION, TypeFrequence.UNIQUE, 1, d, null, null),
                new Operation(2L, 1L, 5L, "Loyer", new BigDecimal("200.00"),
                        TypeTransaction.DEPENSE, TypeFrequence.UNIQUE, 1, d, null, null),
                new Operation(3L, 1L, 6L, "Prime", new BigDecimal("50.00"),
                        TypeTransaction.RECETTE, TypeFrequence.UNIQUE, 1, d, null, null)
        );
        final List<OperationAffichage> aff = new ArrayList<>();

        final BigDecimal solde = calculParMois.appliquerLesOperations(d, aff, ops, BigDecimal.TEN);
        assertThat(solde).isEqualByComparingTo("350.00");
        assertThat(aff).hasSize(3);
    }

    @Test
    public void genererListeOperationsMois_precharge_gereNoSuchElementEtCreationQuinzaine2() {
        final LocalDate d1 = LocalDate.of(2025, 1, 1);
        final LocalDate d2 = LocalDate.of(2025, 1, 2);
        final Compte compte = new Compte(1L, "Livret", new BigDecimal("1000.00"),
                d1, TypeCompte.LIVRET,
                new TreeMap<>(Map.of(d1, new TauxInteret(1L, 1L, d1, new BigDecimal("12.00")))));

        final Perequation interetExistant = new Perequation(5L, 1L, d1, new BigDecimal("99.00"),
                CalculParMois.INTERETS, TypeTransaction.INTERET, true);
        final Map<LocalDate, Perequation> interetsCache = new HashMap<>();
        interetsCache.put(d1, interetExistant);
        interetsCache.put(d2, interetExistant);

        final CalculParMois.DonneesPlagePrechargees precharge = new CalculParMois.DonneesPlagePrechargees(
                compte, new HashMap<>(), interetsCache, new HashMap<>(), List.of());
        final Perequation pereqAvant = new Perequation(1L, 1L, d1, new BigDecimal("1000.00"),
                "Init", TypeTransaction.PEREQUATION, true);

        doThrow(new NoSuchElementException()).when(metierInterface)
                .mettreAJourPerequationOuInteret(any());
        when(metierInterface.creerPerequationOuInteret(any()))
                .thenAnswer(inv -> inv.getArgument(0));

        final List<OperationAffichage> ops =
                calculParMois.genererListeOperationsMois(precharge, d1, pereqAvant);

        assertThat(ops).isNotEmpty();
        verify(metierInterface).mettreAJourPerequationOuInteret(any());
        verify(metierInterface, times(2)).creerPerequationOuInteret(any());
    }

}
