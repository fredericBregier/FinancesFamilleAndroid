package org.famille.finances.metier.dto;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

public class OperationAffichageTest {

    @Test
    public void transformationsVersOperationEtPerequation() {
        final LocalDate d = LocalDate.of(2025, 4, 1);
        final OperationAffichage aff = new OperationAffichage(
                10L, 1L, 2L, "Solde", new BigDecimal("250.00"),
                TypeTransaction.PEREQUATION, d, true);

        final Operation op = aff.transformeOperation();
        assertThat(op.id()).isEqualTo(10L);
        assertThat(op.frequence()).isEqualTo(1);
        assertThat(op.typeFrequence()).isEqualTo(TypeFrequence.UNIQUE);

        final Perequation p = aff.transformePerequation();
        assertThat(p.id()).isEqualTo(10L);
        assertThat(p.isAutomatique()).isTrue();
        assertThat(p.montantReel()).isEqualByComparingTo("250.00");
    }
}
