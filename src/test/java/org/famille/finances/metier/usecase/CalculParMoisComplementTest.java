package org.famille.finances.metier.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.Assert.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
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
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.TreeMap;

public class CalculParMoisComplementTest {

    @Mock
    private Interet interet;
    @Mock
    private MetierInterface metierInterface;

    private CalculParMois calculParMois;

    @Before
    public void setUp() {
        MockitoAnnotations.openMocks(this);
        calculParMois = new CalculParMois(interet, metierInterface);
    }

    @Test
    public void genererListeOperationsMois_borneInverseeRetourneSolde() {
        final Compte compte = new Compte(1L, "Courant", BigDecimal.TEN, LocalDate.of(2025, 1, 1),
                TypeCompte.COURANT, new TreeMap<>());
        final LocalDate d = LocalDate.of(2025, 2, 1);

        final BigDecimal solde =
                calculParMois.genererListeOperationsMois(compte, d, d, new BigDecimal("500.00"),
                        new ArrayList<>());

        assertThat(solde).isEqualByComparingTo("500.00");
    }

    @Test
    public void prechargerEtGenerer_avecInteretsEtFallbackCreationSurNoSuchElement() {
        final TreeMap<LocalDate, TauxInteret> taux = new TreeMap<>();
        taux.put(LocalDate.of(2025, 1, 1),
                new TauxInteret(1, 1, LocalDate.of(2025, 1, 1), new BigDecimal("3.00")));
        final Compte compte =
                new Compte(1L, "Livret", new BigDecimal("1000.00"), LocalDate.of(2025, 1, 1),
                        TypeCompte.LIVRET, taux);

        final LocalDate debutMois = LocalDate.of(2025, 1, 1);
        final LocalDate finInclusive = LocalDate.of(2025, 1, 31);

        final Operation opUniqueSansDate =
                new Operation(1L, 1L, 1L, "SansDate", BigDecimal.TEN, TypeTransaction.DEPENSE,
                        TypeFrequence.UNIQUE, 1, null, null, null);
        final Perequation interetExistant15 =
                new Perequation(10L, 1L, LocalDate.of(2025, 1, 15), new BigDecimal("1.00"),
                        CalculParMois.INTERETS, TypeTransaction.INTERET, true);
        final Perequation pereqManuelle =
                new Perequation(20L, 1L, LocalDate.of(2025, 1, 10), new BigDecimal("1200.00"),
                        "Ajustement", TypeTransaction.PEREQUATION, false);

        when(metierInterface.recupererCompte(1L)).thenReturn(Optional.of(compte));
        when(metierInterface.recupererOperationsPlage(1L, debutMois, finInclusive)).thenReturn(
                List.of(opUniqueSansDate));
        when(metierInterface.listerPerequationsPlage(1L, debutMois, finInclusive)).thenReturn(
                List.of(pereqManuelle));
        when(metierInterface.listerInteretsPlage(1L, debutMois, finInclusive)).thenReturn(
                List.of(interetExistant15));

        when(interet.calculInteretQuinzaine(eq(compte), any(), any())).thenReturn(
                new BigDecimal("2.50"));
        doThrow(new NoSuchElementException("absent")).when(metierInterface)
                .mettreAJourPerequationOuInteret(any());
        when(metierInterface.creerPerequationOuInteret(any())).thenAnswer(
                inv -> inv.getArgument(0));

        final CalculParMois.DonneesPlagePrechargees precharge =
                calculParMois.prechargerPlage(1L, debutMois, finInclusive);
        final Perequation avant =
                new Perequation(-1L, 1L, LocalDate.of(2024, 12, 31), new BigDecimal("1000.00"),
                        "Init", TypeTransaction.PEREQUATION, true);

        final List<OperationAffichage> lignes =
                calculParMois.genererListeOperationsMois(precharge, debutMois, avant);

        assertThat(lignes).isNotEmpty();
        verify(metierInterface, times(2)).creerPerequationOuInteret(any());
    }

    @Test
    public void genererListeOperationsMois_interetsNulsInvalidentCachesEtSupprimentLendemain() {
        final TreeMap<LocalDate, TauxInteret> taux = new TreeMap<>();
        taux.put(LocalDate.of(2025, 1, 1),
                new TauxInteret(1, 1, LocalDate.of(2025, 1, 1), new BigDecimal("3.00")));
        final Compte compte = new Compte(1L, "Livret", BigDecimal.ZERO, LocalDate.of(2025, 1, 1),
                TypeCompte.LIVRET, taux);
        final LocalDate debutMois = LocalDate.of(2025, 1, 1);
        final LocalDate finInclusive = LocalDate.of(2025, 1, 31);
        final LocalDate dateQuinzaine = LocalDate.of(2025, 1, 16);

        final Perequation interetExistant =
                new Perequation(10L, 1L, dateQuinzaine, new BigDecimal("5.00"),
                        CalculParMois.INTERETS, TypeTransaction.INTERET, true);
        final Perequation perequationFuture =
                new Perequation(11L, 1L, dateQuinzaine.plusDays(1), new BigDecimal("100.00"),
                        "Ajustement", TypeTransaction.PEREQUATION, true);

        final List<Perequation> interetsPlage = new ArrayList<>();
        interetsPlage.add(interetExistant);
        final List<Perequation> perequationsPlage = new ArrayList<>();
        perequationsPlage.add(perequationFuture);

        when(metierInterface.recupererCompte(1L)).thenReturn(Optional.of(compte));
        when(metierInterface.recupererOperationsPlage(1L, debutMois, finInclusive)).thenReturn(
                new ArrayList<>());
        when(metierInterface.listerPerequationsPlage(1L, debutMois, finInclusive)).thenReturn(
                perequationsPlage);
        when(metierInterface.listerInteretsPlage(1L, debutMois, finInclusive)).thenReturn(
                interetsPlage);
        when(interet.calculInteretQuinzaine(any(), any(), any())).thenReturn(BigDecimal.ZERO);

        final CalculParMois.DonneesPlagePrechargees precharge =
                calculParMois.prechargerPlage(1L, debutMois, finInclusive);
        final Perequation avant = new Perequation(-1L, 1L, dateQuinzaine, BigDecimal.ZERO, "Init",
                TypeTransaction.PEREQUATION, true);

        calculParMois.genererListeOperationsMois(precharge, debutMois, avant);

        verify(metierInterface).supprimerInteretsEtPerequationsDuLendemain(1L, dateQuinzaine);
        assertFalse(precharge.perequationsParDate().containsKey(dateQuinzaine.plusDays(1)));
    }

    @Test
    public void genererListeOperationsMois_interetInchangeNeDeclencheAucuneEcriture() {
        final TreeMap<LocalDate, TauxInteret> taux = new TreeMap<>();
        taux.put(LocalDate.of(2025, 1, 1),
                new TauxInteret(1, 1, LocalDate.of(2025, 1, 1), new BigDecimal("3.00")));
        final Compte compte =
                new Compte(1L, "Livret", new BigDecimal("1000.00"), LocalDate.of(2025, 1, 1),
                        TypeCompte.LIVRET, taux);
        final LocalDate debutMois = LocalDate.of(2025, 1, 1);
        final LocalDate finInclusive = LocalDate.of(2025, 1, 31);

        final Perequation interetExistant1 =
                new Perequation(9L, 1L, LocalDate.of(2025, 1, 1), new BigDecimal("2.50"),
                        CalculParMois.INTERETS, TypeTransaction.INTERET, true);
        final Perequation interetExistant15 =
                new Perequation(10L, 1L, LocalDate.of(2025, 1, 15), new BigDecimal("2.50"),
                        CalculParMois.INTERETS, TypeTransaction.INTERET, true);
        final Perequation interetExistant16 =
                new Perequation(11L, 1L, LocalDate.of(2025, 1, 16), new BigDecimal("2.50"),
                        CalculParMois.INTERETS, TypeTransaction.INTERET, true);

        when(metierInterface.recupererCompte(1L)).thenReturn(Optional.of(compte));
        when(metierInterface.recupererOperationsPlage(1L, debutMois, finInclusive)).thenReturn(
                List.of());
        when(metierInterface.listerPerequationsPlage(1L, debutMois, finInclusive)).thenReturn(
                List.of());
        when(metierInterface.listerInteretsPlage(1L, debutMois, finInclusive)).thenReturn(
                List.of(interetExistant1, interetExistant15, interetExistant16));
        when(interet.calculInteretQuinzaine(eq(compte), any(), any())).thenReturn(
                new BigDecimal("2.50"));

        final CalculParMois.DonneesPlagePrechargees precharge =
                calculParMois.prechargerPlage(1L, debutMois, finInclusive);
        final Perequation avant =
                new Perequation(-1L, 1L, LocalDate.of(2024, 12, 31), new BigDecimal("1000.00"),
                        "Init", TypeTransaction.PEREQUATION, true);

        calculParMois.genererListeOperationsMois(precharge, debutMois, avant);

        verify(metierInterface, never()).creerPerequationOuInteret(any());
        verify(metierInterface, never()).mettreAJourPerequationOuInteret(any());
        verify(metierInterface, never()).supprimerInteretsEtPerequationsDuLendemain(anyLong(),
                any());
    }

}