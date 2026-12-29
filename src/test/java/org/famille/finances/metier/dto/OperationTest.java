package org.famille.finances.metier.dto;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

public class OperationTest {

    @Test
    public void activeACetteDate_unique() {
        final LocalDate debut = LocalDate.of(2025, 1, 10);
        final Operation op = new Operation(1L, 1L, 5L, "Achat", BigDecimal.TEN,
                TypeTransaction.DEPENSE, TypeFrequence.UNIQUE, 1, debut, null, null);

        assertThat(op.activeACetteDate(debut)).isTrue();
        assertThat(op.activeACetteDate(debut.plusDays(1))).isFalse();
        assertThat(op.activeACetteDate(debut.minusDays(1))).isFalse();
    }

    @Test
    public void activeACetteDate_hebdomadaireMensuelAnnuel() {
        final LocalDate debut = LocalDate.of(2025, 1, 31);
        final Operation hebdo = new Operation(2L, 1L, 5L, "Hebdo", BigDecimal.TEN,
                TypeTransaction.DEPENSE, TypeFrequence.HEBDOMADAIRE, 2, debut, debut.plusWeeks(6),
                null);
        assertThat(hebdo.activeACetteDate(debut)).isTrue();
        assertThat(hebdo.activeACetteDate(debut.plusWeeks(1))).isFalse();
        assertThat(hebdo.activeACetteDate(debut.plusWeeks(2))).isTrue();
        assertThat(hebdo.activeACetteDate(debut.plusWeeks(8))).isFalse();

        final Operation mensuel = new Operation(3L, 1L, 5L, "Mensuel", BigDecimal.TEN,
                TypeTransaction.DEPENSE, TypeFrequence.MENSUEL, 1, debut, null, null);
        assertThat(mensuel.activeACetteDate(LocalDate.of(2025, 2, 28))).isTrue();
        assertThat(mensuel.activeACetteDate(LocalDate.of(2025, 2, 27))).isFalse();

        final Operation annuel = new Operation(4L, 1L, 5L, "Annuel", BigDecimal.TEN,
                TypeTransaction.RECETTE, TypeFrequence.ANNUEL, 2, LocalDate.of(2025, 5, 10), null,
                null);
        assertThat(annuel.activeACetteDate(LocalDate.of(2026, 5, 10))).isFalse();
        assertThat(annuel.activeACetteDate(LocalDate.of(2027, 5, 10))).isTrue();
    }

    @Test
    public void transforme_creeOperationAffichage() {
        final LocalDate debut = LocalDate.of(2025, 1, 1);
        final Operation op = new Operation(1L, 2L, 3L, "Test", BigDecimal.ONE,
                TypeTransaction.DEPENSE, TypeFrequence.UNIQUE, 1, debut, null, null);
        final OperationAffichage aff = op.transforme(debut.plusDays(5));

        assertThat(aff.id()).isEqualTo(1L);
        assertThat(aff.date()).isEqualTo(debut.plusDays(5));
        assertThat(aff.debut()).isEqualTo(debut);
    }
}
