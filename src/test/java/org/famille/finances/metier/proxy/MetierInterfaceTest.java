package org.famille.finances.metier.proxy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.famille.finances.backend.compte.CompteRepository;
import org.famille.finances.backend.nature.NatureRepository;
import org.famille.finances.backend.operation.OperationRepository;
import org.famille.finances.backend.perequation.PerequationRepository;
import org.famille.finances.metier.dto.Compte;
import org.famille.finances.metier.dto.Nature;
import org.famille.finances.metier.dto.Operation;
import org.famille.finances.metier.dto.OperationAffichage;
import org.famille.finances.metier.dto.Perequation;
import org.famille.finances.metier.dto.TauxInteret;
import org.famille.finances.metier.dto.TypeCompte;
import org.famille.finances.metier.dto.TypeFrequence;
import org.famille.finances.metier.dto.TypeTransaction;
import org.junit.Before;
import org.junit.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;

public class MetierInterfaceTest {

    @Mock
    private CompteRepository compteRepository;
    @Mock
    private NatureRepository natureRepository;
    @Mock
    private PerequationRepository perequationRepository;
    @Mock
    private OperationRepository operationRepository;

    private MetierInterface metier;

    @Before
    public void setUp() {
        MockitoAnnotations.openMocks(this);
        metier = new MetierInterface(
                compteRepository, natureRepository, perequationRepository, operationRepository);
    }

    private Compte compte(final long id, final LocalDate dateDebut,
                          final TreeMap<LocalDate, TauxInteret> taux) {
        return new Compte(id, "Compte " + id, BigDecimal.TEN, dateDebut, TypeCompte.COURANT, taux);
    }

    private Operation operation(final long id, final long idCompte, final long idNature,
                                final LocalDate debut) {
        return new Operation(id, idCompte, idNature, "Op " + id, BigDecimal.TEN,
                TypeTransaction.DEPENSE, TypeFrequence.UNIQUE, 1, debut, debut, null);
    }

    @Test
    public void listerTauxPourCompte_retourneListeOuVide() {
        final LocalDate d = LocalDate.of(2026, 1, 1);
        final TauxInteret t = new TauxInteret(1L, 10L, d, new BigDecimal("2.0"));
        final TreeMap<LocalDate, TauxInteret> map = new TreeMap<>();
        map.put(d, t);

        when(compteRepository.recupererCompte(10L)).thenReturn(Optional.of(compte(10L, d, map)));
        when(compteRepository.recupererCompte(99L)).thenReturn(Optional.empty());

        assertThat(metier.listerTauxPourCompte(10L)).containsExactly(t);
        assertThat(metier.listerTauxPourCompte(99L)).isEmpty();
    }

    @Test
    public void delegationsComptesTauxEtNatures() {
        final LocalDate d = LocalDate.of(2026, 2, 1);
        final Compte c = compte(1L, d, new TreeMap<>());
        final Nature n = new Nature(5L, "Alimentation");
        final TauxInteret t = new TauxInteret(2L, 1L, d, BigDecimal.ONE);

        when(compteRepository.listerComptes()).thenReturn(List.of(c));
        when(compteRepository.recupererCompte(1L)).thenReturn(Optional.of(c));
        when(compteRepository.creerCompte(c)).thenReturn(c);
        when(compteRepository.creerTaux(1L, d, BigDecimal.ONE)).thenReturn(t);
        when(natureRepository.listNatures()).thenReturn(List.of(n));
        when(natureRepository.listAllNatures()).thenReturn(List.of(n));
        when(natureRepository.creerNature("Alimentation")).thenReturn(n);

        assertThat(metier.listerComptes()).containsExactly(c);
        assertThat(metier.recupererCompte(1L)).contains(c);
        assertThat(metier.creerCompte(c)).isEqualTo(c);
        metier.mettreAJourCompte(c);
        metier.supprimerCompte(1L);
        assertThat(metier.creerTaux(1L, d, BigDecimal.ONE)).isEqualTo(t);
        metier.mettreAJourTaux(2L, d, BigDecimal.ONE);
        metier.supprimerTaux(2L);
        assertThat(metier.listerNatures()).containsExactly(n);
        assertThat(metier.listerAllNatures()).containsExactly(n);
        assertThat(metier.creerNature("Alimentation")).isEqualTo(n);
        metier.mettreAJourNature(5L, "Courses");

        verify(compteRepository).mettreAJourCompte(c);
        verify(compteRepository).supprimerCompte(1L);
        verify(compteRepository).mettreAJourTaux(2L, d, BigDecimal.ONE);
        verify(compteRepository).supprimerTaux(2L);
        verify(natureRepository).mettreAJourNature(5L, "Courses");
    }

    @Test
    public void perequationsEtOperations_delegationsEtNettoyage() {
        final LocalDate d = LocalDate.of(2026, 3, 10);
        final Perequation p = new Perequation(1L, 2L, d, BigDecimal.ZERO, "P",
                TypeTransaction.PEREQUATION, false);
        final Operation op = operation(3L, 2L, 4L, d);
        final UUID virement = UUID.randomUUID();
        final OperationAffichage opAff = op.transforme(d);

        when(perequationRepository.ajouterPerequationOuInteret(p)).thenReturn(p);
        when(perequationRepository.dernierPerequationAvantDate(2L, d, Optional.empty()))
                .thenReturn(Optional.of(p));
        when(perequationRepository.interetADate(2L, d)).thenReturn(Optional.of(p));
        when(perequationRepository.listerPerequationsPourCompte(2L, d, d, Optional.of(true)))
                .thenReturn(List.of(p));
        when(perequationRepository.listerPerequationsPourNature(4L)).thenReturn(List.of(p));
        when(perequationRepository.listerInteretsPlage(2L, d, d)).thenReturn(List.of(p));
        when(perequationRepository.listerPerequationsPlage(2L, d, d)).thenReturn(List.of(p));
        when(operationRepository.recupererOperationsPlage(2L, d, d)).thenReturn(List.of(op));
        when(operationRepository.recupererOperationsADate(2L, d)).thenReturn(List.of(op));
        when(operationRepository.listerOperationsPourNature(4L, d, d)).thenReturn(List.of(op));
        when(operationRepository.listerOperationsPourNature(4L)).thenReturn(List.of(op));
        when(operationRepository.recupereVirement(virement)).thenReturn(List.of(op));
        when(operationRepository.creerOperation(op)).thenReturn(op);

        assertThat(metier.creerPerequationOuInteret(p)).isEqualTo(p);
        verify(perequationRepository).effacerPerequationsOuInterets(2L, d.plusDays(1));

        metier.mettreAJourPerequationOuInteret(p);
        verify(perequationRepository).updatePerequationOuInteret(p);

        metier.supprimerPerequationOuInteret(1L);
        verify(perequationRepository).effacerPerequationOuInteret(1L);

        assertThat(metier.dernierPerequationAvantDate(2L, d, Optional.empty())).contains(p);
        assertThat(metier.interetADate(2L, d)).contains(p);
        assertThat(
                metier.listerPerequationsPourCompte(2L, d, d, Optional.of(true))).containsExactly(
                p);
        assertThat(metier.listerPerequationsPourNature(4L)).containsExactly(p);
        assertThat(metier.listerInteretsPlage(2L, d, d)).containsExactly(p);
        assertThat(metier.listerPerequationsPlage(2L, d, d)).containsExactly(p);
        assertThat(metier.recupererOperationsPlage(2L, d, d)).containsExactly(op);
        assertThat(metier.recupererOperationsADate(2L, d)).containsExactly(op);
        assertThat(metier.listerOperationsPourNature(4L, d, d)).containsExactly(op);
        assertThat(metier.listerOperationsPourNature(4L)).containsExactly(op);
        assertThat(metier.recupereVirement(virement)).containsExactly(op);
        assertThat(metier.creerOperation(op)).isEqualTo(op);

        metier.mettreAJourOperation(op);
        verify(operationRepository).updateOperation(op);

        metier.supprimerOperationsRecurrentes(opAff);
        verify(perequationRepository).effacerInterets(2L, d);
        verify(operationRepository).removeOperation(3L);
    }

    @Test
    public void supprimerNatureEtDependances_ignoreNullEtNettoieDepuisDateMinParCompte() {
        final LocalDate d1 = LocalDate.of(2026, 5, 10);
        final LocalDate d2 = LocalDate.of(2026, 3, 2);
        final Operation op1 = operation(1L, 100L, 7L, d1);
        final Operation op2 = operation(2L, 100L, 7L, d2);
        final Operation opSansDate = operation(3L, 200L, 7L, null);

        when(operationRepository.listerOperationsPourNature(7L))
                .thenReturn(Arrays.asList(null, opSansDate, op1, op2));

        metier.supprimerNatureEtDependances(7L);

        verify(operationRepository).removeOperationsByNature(7L);
        verify(natureRepository).supprimerNature(7L);
        verify(perequationRepository).effacerPerequationsOuInterets(100L, d2);
        verify(perequationRepository).effacerInterets(100L, d2.minusDays(1));
    }

    @Test
    public void forcerNettoyagePerequationsAutomatiques_gereCompteNullEtDateDebutNull() {
        final LocalDate d = LocalDate.of(2026, 1, 15);
        final Compte c1 = compte(1L, d, new TreeMap<>());
        final Compte c2 = compte(2L, null, new TreeMap<>());

        when(compteRepository.listerComptes()).thenReturn(Arrays.asList(null, c1, c2));

        metier.forcerNettoyagePerequationsAutomatiques();

        verify(perequationRepository).effacerPerequationsOuInterets(1L, d);
        verify(perequationRepository).effacerInterets(1L, d.minusDays(1));
        verify(perequationRepository).effacerInterets(2L, LocalDate.MIN);
    }
}
