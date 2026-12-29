package org.famille.finances.metier.dto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.AssertionsForClassTypes.assertThatThrownBy;

import org.junit.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

public class OperationComplementTest {

    @Test
    public void activeACetteDate_bornesDebutEtFin() {
        final LocalDate debut = LocalDate.of(2025, 3, 10);
        final LocalDate fin = LocalDate.of(2025, 3, 20);
        final Operation op = new Operation(1L, 1L, 2L, "Test", BigDecimal.TEN,
                TypeTransaction.DEPENSE, TypeFrequence.MENSUEL, 1, debut, fin, null);

        assertThat(op.activeACetteDate(LocalDate.of(2025, 3, 9))).isFalse();
        assertThat(op.activeACetteDate(LocalDate.of(2025, 3, 21))).isFalse();
    }

    @Test
    public void activeACetteDate_frequenceZeroEtCasLimites() {
        final LocalDate debut = LocalDate.of(2025, 1, 15);

        final Operation hebdoFreqZero = new Operation(1L, 1L, 2L, "Hebdo0", BigDecimal.ONE,
                TypeTransaction.DEPENSE, TypeFrequence.HEBDOMADAIRE, 0, debut, null, null);
        assertThat(hebdoFreqZero.activeACetteDate(debut.plusDays(3))).isFalse();
        assertThat(hebdoFreqZero.activeACetteDate(debut.plusWeeks(1))).isTrue();

        final Operation mensuelFreqZero = new Operation(2L, 1L, 2L, "Mens0", BigDecimal.ONE,
                TypeTransaction.DEPENSE, TypeFrequence.MENSUEL, 0, debut, null, null);
        assertThat(mensuelFreqZero.activeACetteDate(LocalDate.of(2025, 1, 16))).isFalse();
        assertThat(mensuelFreqZero.activeACetteDate(LocalDate.of(2025, 4, 15))).isTrue();

        final Operation annuelFreqZero = new Operation(3L, 1L, 2L, "Ann0", BigDecimal.ONE,
                TypeTransaction.RECETTE, TypeFrequence.ANNUEL, 0, debut, null, null);
        assertThat(annuelFreqZero.activeACetteDate(LocalDate.of(2026, 1, 16))).isFalse();
        assertThat(annuelFreqZero.activeACetteDate(LocalDate.of(2027, 1, 15))).isTrue();
    }

    @Test
    public void activeACetteDate_typeFrequenceNullRetourneFalse() {
        final LocalDate debut = LocalDate.of(2025, 1, 15);
        final Operation op = new Operation(1L, 1L, 2L, "NullFreq", BigDecimal.ONE,
                TypeTransaction.DEPENSE, null, 1, debut, null, null);

        assertThatThrownBy(() -> op.activeACetteDate(debut)).isInstanceOf(
                NullPointerException.class);
    }
}