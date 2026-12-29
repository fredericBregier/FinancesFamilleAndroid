package org.famille.finances.metier.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.TreeMap;

public class CalculParMoisTest {
    @Mock
    private Interet interet;

    @Mock
    private MetierInterface metier;

    private CalculParMois calculParMois;
    private Compte compteLivret;

    @Before
    public void setUp() {
        MockitoAnnotations.openMocks(this);
        calculParMois = new CalculParMois(interet, metier);

        final TreeMap<LocalDate, TauxInteret> taux = new TreeMap<>();
        taux.put(LocalDate.of(2025, 1, 1), new TauxInteret(1, 1, LocalDate.of(2025, 1, 1),
                new BigDecimal("0.03")));

        compteLivret = new Compte(
                1L,
                "Livret A",
                new BigDecimal("1000.00"),
                LocalDate.of(2025, 1, 1),
                TypeCompte.LIVRET,
                taux);

        when(interet.calculInteretQuinzaine(any(), any(), any())).thenReturn(BigDecimal.ZERO);
        when(metier.recupererCompte(1L)).thenReturn(Optional.of(compteLivret));
        when(metier.recupererOperationsPlage(eq(1L), any(), any())).thenReturn(
                Collections.emptyList());
        when(metier.listerPerequationsPlage(eq(1L), any(), any())).thenReturn(
                Collections.emptyList());
        when(metier.listerInteretsPlage(eq(1L), any(), any())).thenReturn(Collections.emptyList());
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

        final CalculParMois.DonneesPlagePrechargees precharge =
                new CalculParMois.DonneesPlagePrechargees(
                        compte, new HashMap<>(), interetsCache, new HashMap<>(), List.of());
        final Perequation pereqAvant = new Perequation(1L, 1L, d1, new BigDecimal("1000.00"),
                "Init", TypeTransaction.PEREQUATION, true);

        when(interet.calculInteretQuinzaine(any(), any(), any())).thenReturn(
                new BigDecimal("5.00"));
        doThrow(new NoSuchElementException()).when(metier)
                .mettreAJourPerequationOuInteret(any());
        when(metier.creerPerequationOuInteret(any()))
                .thenAnswer(inv -> inv.getArgument(0));

        final List<OperationAffichage> ops =
                calculParMois.genererListeOperationsMois(precharge, d1, pereqAvant);

        assertThat(ops).isNotEmpty();
        verify(metier).mettreAJourPerequationOuInteret(any());
        verify(metier, times(2)).creerPerequationOuInteret(any());
    }

    @Test
    public void dernierPerequation_quandAucuneEnBase_retournePerequationInitialeDuCompte() {
        final LocalDate dateRef = LocalDate.of(2025, 6, 15);
        when(metier.recupererCompte(1L)).thenReturn(Optional.of(compteLivret));
        when(metier.dernierPerequationAvantDate(eq(1L), eq(LocalDate.of(2025, 6, 1)), any()))
                .thenReturn(Optional.empty());
        when(metier.creerPerequationOuInteret(any())).thenAnswer(inv -> inv.getArgument(0));

        final Perequation res = calculParMois.dernierPerequation(dateRef, 1L);

        assertNotNull(res);
        assertEquals(LocalDate.of(2025, 6, 1), res.date());
        assertEquals(CalculParMois.AUTOMATIQUE, res.libelle());
    }

    @Test
    public void dernierPerequation_quandExisteEnBase_laRetourne() {
        final LocalDate dateRef = LocalDate.of(2025, 6, 15);
        final Perequation p = new Perequation(
                10L, 1L, LocalDate.of(2025, 5, 1),
                new BigDecimal("1200.00"), "Ajustement",
                TypeTransaction.PEREQUATION, false
        );
        when(metier.recupererCompte(1L)).thenReturn(Optional.of(compteLivret));
        when(metier.dernierPerequationAvantDate(eq(1L), eq(LocalDate.of(2025, 6, 1)), any()))
                .thenReturn(Optional.of(p));
        when(metier.creerPerequationOuInteret(any())).thenAnswer(inv -> inv.getArgument(0));

        final Perequation res = calculParMois.dernierPerequation(dateRef, 1L);

        assertNotNull(res);
        assertEquals(LocalDate.of(2025, 6, 1), res.date());
    }

    @Test(expected = IllegalArgumentException.class)
    public void getCompte_quandIntrouvable_leveException() {
        when(metier.recupererCompte(99L)).thenReturn(Optional.empty());
        when(metier.dernierPerequationAvantDate(eq(99L), any(), any())).thenReturn(
                Optional.empty());

        calculParMois.dernierPerequation(LocalDate.of(2025, 6, 1), 99L);
    }

    @Test
    public void prechargerPlage_et_genererListeOperationsMois_avecOperationsEtPerequations() {
        final LocalDate debut = LocalDate.of(2025, 1, 1);
        final LocalDate fin = LocalDate.of(2025, 1, 31);

        final Operation op = new Operation(
                100L, 1L, 2L, "Salaire",
                new BigDecimal("2000.00"),
                TypeTransaction.RECETTE,
                TypeFrequence.MENSUEL,
                1, debut, fin, null
        );
        final Perequation p = new Perequation(
                5L, 1L, LocalDate.of(2025, 1, 10),
                new BigDecimal("1500.00"), "Recalage",
                TypeTransaction.PEREQUATION, false
        );

        when(metier.recupererCompte(1L)).thenReturn(Optional.of(compteLivret));
        when(metier.recupererOperationsPlage(eq(1L), any(), any())).thenReturn(List.of(op));
        when(metier.listerPerequationsPlage(eq(1L), any(), any())).thenReturn(List.of(p));
        when(metier.listerInteretsPlage(eq(1L), any(), any())).thenReturn(Collections.emptyList());
        when(interet.calculInteretQuinzaine(any(), any(), any())).thenReturn(BigDecimal.ZERO);

        final CalculParMois.DonneesPlagePrechargees precharge =
                calculParMois.prechargerPlage(1L, debut, fin);
        final List<OperationAffichage> resultat =
                calculParMois.genererListeOperationsMois(precharge, debut, p);

        assertNotNull(resultat);
        assertFalse(resultat.isEmpty());
    }

    @Test
    public void genererListeOperationsMois_sansPrechargement_retourneListe() {
        final LocalDate dateMois = LocalDate.of(2025, 2, 1);
        final Perequation pInit = new Perequation(
                1L, 1L, LocalDate.of(2025, 1, 1),
                new BigDecimal("1000.00"), "Init",
                TypeTransaction.PEREQUATION, false
        );

        when(metier.recupererCompte(1L)).thenReturn(Optional.of(compteLivret));
        when(metier.recupererOperationsPlage(eq(1L), any(), any())).thenReturn(
                Collections.emptyList());
        when(metier.listerPerequationsPlage(eq(1L), any(), any())).thenReturn(
                Collections.emptyList());
        when(metier.listerInteretsPlage(eq(1L), any(), any())).thenReturn(Collections.emptyList());
        when(interet.calculInteretQuinzaine(any(), any(), any())).thenReturn(BigDecimal.ZERO);

        final List<OperationAffichage> ops =
                calculParMois.genererListeOperationsMois(1L, dateMois, pInit);

        assertNotNull(ops);
    }

    @Test
    public void creerPerequationsRetourneLeDernier_avecDeltaPositif() {
        final LocalDate debut = LocalDate.of(2025, 1, 1);
        final LocalDate dateCible = LocalDate.of(2025, 2, 1);
        final Perequation pInit = new Perequation(
                1L, 1L, debut,
                new BigDecimal("1000.00"), "Init",
                TypeTransaction.PEREQUATION, false
        );

        when(metier.recupererOperationsPlage(eq(1L), any(), any())).thenReturn(
                Collections.emptyList());
        when(metier.listerPerequationsPlage(eq(1L), any(), any())).thenReturn(
                Collections.emptyList());
        when(metier.listerInteretsPlage(eq(1L), any(), any())).thenReturn(Collections.emptyList());
        when(interet.calculInteretQuinzaine(any(), any(), any())).thenReturn(
                new BigDecimal("1.25"));
        when(metier.creerPerequationOuInteret(any())).thenAnswer(inv -> inv.getArgument(0));

        final Perequation res =
                calculParMois.creerPerequationsRetourneLeDernier(compteLivret, dateCible, pInit);

        assertNotNull(res);
    }
}
