package org.famille.finances.metier.usecase;

import org.famille.finances.metier.TransactionRunner;
import org.famille.finances.metier.dto.Operation;
import org.famille.finances.metier.dto.OperationAffichage;
import org.famille.finances.metier.dto.TypeFrequence;
import org.famille.finances.metier.dto.TypeTransaction;
import org.famille.finances.metier.dto.VirementAffichage;
import org.famille.finances.metier.proxy.MetierInterface;
import org.junit.Before;
import org.junit.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class VirementServiceTest {

    @Mock
    private CalculDeltaAjustement calculDeltaAjustement;
    @Mock
    private MetierInterface metierInterface;

    private TransactionRunner directRunner;
    private VirementService service;

    @Before
    public void setUp() {
        MockitoAnnotations.openMocks(this);
        directRunner = new TransactionRunner() {
            @Override
            public <T> T inTransaction(final Supplier<T> work) {
                return work.get();
            }
        };
        service = new VirementService(calculDeltaAjustement, metierInterface, directRunner);
    }

    @Test
    public void creerVirement_memeCompte_rejette() {
        final OperationAffichage aff = new OperationAffichage(
                1L, 1L, 4L, "Vir", BigDecimal.TEN, TypeTransaction.DEPENSE,
                TypeFrequence.UNIQUE, LocalDate.of(2025, 1, 1), 1,
                LocalDate.of(2025, 1, 1), null, UUID.randomUUID());

        assertThatThrownBy(() -> service.creerVirement(aff, 1L))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    public void creerEtRecupererVirement_ok() {
        final UUID vid = UUID.randomUUID();
        final LocalDate d = LocalDate.of(2025, 2, 1);
        final OperationAffichage aff = new OperationAffichage(
                10L, 1L, 4L, "Vir", new BigDecimal("100.00"), TypeTransaction.DEPENSE,
                TypeFrequence.UNIQUE, d, 1, d, null, vid);
        final Operation opSrc = aff.transformeOperation();
        final Operation opDst = new Operation(
                11L, 2L, 4L, "Vir", new BigDecimal("100.00"), TypeTransaction.RECETTE,
                TypeFrequence.UNIQUE, 1, d, null, vid);

        when(metierInterface.creerOperation(any())).thenReturn(opSrc, opDst);
        when(metierInterface.recupereVirement(vid)).thenReturn(List.of(opSrc, opDst));

        final Operation res = service.creerVirement(aff, 2L);
        assertThat(res.id()).isEqualTo(10L);
        verify(metierInterface, times(2)).creerOperation(any());
        verify(calculDeltaAjustement).invalideDeltaCompte(1L, d);
        verify(calculDeltaAjustement).invalideDeltaCompte(2L, d);

        final VirementAffichage rec = service.recupererVirement(aff);
        assertThat(rec.idCompteCible()).isEqualTo(2L);
    }

    @Test
    public void recupererVirement_recetteEnPremier_etInvalide() {
        final UUID vid = UUID.randomUUID();
        final LocalDate d = LocalDate.of(2025, 2, 1);
        final OperationAffichage aff = new OperationAffichage(
                10L, 1L, 4L, "Vir", new BigDecimal("100.00"), TypeTransaction.DEPENSE,
                TypeFrequence.UNIQUE, d, 1, d, null, vid);
        final Operation opDst = new Operation(
                11L, 2L, 4L, "Vir", new BigDecimal("100.00"), TypeTransaction.RECETTE,
                TypeFrequence.UNIQUE, 1, d, null, vid);
        final Operation opSrc = aff.transformeOperation();

        when(metierInterface.recupereVirement(vid)).thenReturn(List.of(opDst, opSrc));
        final VirementAffichage rec = service.recupererVirement(aff);
        assertThat(rec.idCompteCible()).isEqualTo(2L);

        when(metierInterface.recupereVirement(vid)).thenReturn(List.of(opSrc));
        assertThatThrownBy(() -> service.recupererVirement(aff))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    public void modifierVirement_ok_etErreurs() {
        final UUID vid = UUID.randomUUID();
        final LocalDate d = LocalDate.of(2025, 3, 1);
        final OperationAffichage modifie = new OperationAffichage(
                10L, 1L, 4L, "VirMod", new BigDecimal("200.00"), TypeTransaction.DEPENSE,
                TypeFrequence.UNIQUE, d, 1, d, null, vid);

        assertThatThrownBy(() -> service.modifierVirement(modifie, 1L))
                .isInstanceOf(IllegalArgumentException.class);

        when(metierInterface.recupereVirement(vid)).thenReturn(List.of());
        assertThatThrownBy(() -> service.modifierVirement(modifie, 3L))
                .isInstanceOf(IllegalArgumentException.class);

        final Operation op1 = new Operation(10L, 1L, 4L, "Vir", new BigDecimal("100.00"),
                TypeTransaction.DEPENSE, TypeFrequence.UNIQUE, 1, d, null, vid);
        final Operation op2 = new Operation(11L, 2L, 4L, "Vir", new BigDecimal("100.00"),
                TypeTransaction.RECETTE, TypeFrequence.UNIQUE, 1, d, null, vid);
        when(metierInterface.recupereVirement(vid)).thenReturn(List.of(op1, op2));

        final Operation res = service.modifierVirement(modifie, 3L);
        assertThat(res.id()).isEqualTo(10L);
        verify(metierInterface, times(2)).mettreAJourOperation(any());
        verify(calculDeltaAjustement, times(2)).invalideDeltaCompte(1L, d);
        verify(calculDeltaAjustement).invalideDeltaCompte(2L, d);
        verify(calculDeltaAjustement).invalideDeltaCompte(3L, d);
    }

    @Test
    public void supprimerVirement_ok_etInvalide() {
        final UUID vid = UUID.randomUUID();
        final LocalDate d = LocalDate.of(2025, 4, 1);
        final OperationAffichage aff = new OperationAffichage(
                10L, 1L, 4L, "Vir", new BigDecimal("100.00"), TypeTransaction.DEPENSE,
                TypeFrequence.UNIQUE, d, 1, d, null, vid);

        when(metierInterface.recupereVirement(vid)).thenReturn(List.of());
        assertThatThrownBy(() -> service.supprimerVirement(aff))
                .isInstanceOf(IllegalArgumentException.class);

        final Operation op1 = aff.transformeOperation();
        final Operation op2 = new Operation(11L, 2L, 4L, "Vir", new BigDecimal("100.00"),
                TypeTransaction.RECETTE, TypeFrequence.UNIQUE, 1, d, null, vid);
        when(metierInterface.recupereVirement(vid)).thenReturn(List.of(op1, op2));

        service.supprimerVirement(aff);
        verify(metierInterface).supprimerOperation(10L);
        verify(metierInterface).supprimerOperation(11L);
        verify(calculDeltaAjustement).invalideDeltaCompte(1L, d);
        verify(calculDeltaAjustement).invalideDeltaCompte(2L, d);
    }

    @Test
    public void supprimerVirementIsole_tousLesCas() {
        final UUID vid = UUID.randomUUID();
        final LocalDate d = LocalDate.of(2025, 5, 1);
        final OperationAffichage sansId = new OperationAffichage(
                0L, 1L, 4L, "Vir", new BigDecimal("100.00"), TypeTransaction.DEPENSE,
                TypeFrequence.UNIQUE, d, 1, d, null, vid);
        when(metierInterface.recupereVirement(vid)).thenReturn(List.of());
        service.supprimerVirementIsole(sansId);
        verify(metierInterface, never()).supprimerOperation(0L);

        final OperationAffichage avecId = new OperationAffichage(
                20L, 1L, 4L, "Vir", new BigDecimal("100.00"), TypeTransaction.DEPENSE,
                TypeFrequence.UNIQUE, d, 1, d, null, vid);
        service.supprimerVirementIsole(avecId);
        verify(metierInterface).supprimerOperation(20L);

        final Operation op1 = new Operation(21L, 2L, 4L, "Vir", new BigDecimal("100.00"),
                TypeTransaction.RECETTE, TypeFrequence.UNIQUE, 1, d, null, vid);
        when(metierInterface.recupereVirement(vid)).thenReturn(List.of(op1));
        service.supprimerVirementIsole(avecId);
        verify(metierInterface).supprimerOperation(21L);
        verify(calculDeltaAjustement).invalideDeltaCompte(2L, d);
    }
}
