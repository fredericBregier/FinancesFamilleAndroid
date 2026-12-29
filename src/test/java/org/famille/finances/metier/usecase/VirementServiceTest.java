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
import static org.mockito.Mockito.doAnswer;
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
}
