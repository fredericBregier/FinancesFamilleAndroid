package org.famille.finances.metier.usecase;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

public class CalculPretBancaireTest {

    @Test
    public void calculerMensualite_etCapital_etDuree_valides() {
        final LocalDate d = LocalDate.of(2025, 1, 1);
        final CalculPretBancaire.ResultatSimulationPret resMens =
                CalculPretBancaire.calculerMensualite(
                        new BigDecimal("100000.00"), new BigDecimal("3.00"), 120, 0, d);
        assertThat(resMens.valide()).isTrue();
        assertThat(resMens.mensualite()).isGreaterThan(BigDecimal.ZERO);

        final CalculPretBancaire.ResultatSimulationPret resCap =
                CalculPretBancaire.calculerCapital(
                        resMens.mensualite(), new BigDecimal("3.00"), 120, 0, d);
        assertThat(resCap.valide()).isTrue();
        assertThat(resCap.capitalEmprunte()).isBetween(
                new BigDecimal("99500.00"), new BigDecimal("100500.00"));

        final CalculPretBancaire.ResultatSimulationPret resDuree =
                CalculPretBancaire.calculerDuree(
                        new BigDecimal("100000.00"), resMens.mensualite(),
                        new BigDecimal("3.00"), 0, d);
        assertThat(resDuree.valide()).isTrue();
        assertThat(resDuree.dureeMois()).isEqualTo(120);
    }

    @Test
    public void casLimitesEtErreurs() {
        final LocalDate d = LocalDate.of(2025, 1, 1);
        assertThat(CalculPretBancaire.calculerMensualite(BigDecimal.ZERO, BigDecimal.ONE, 12, 0, d)
                .valide())
                .isFalse();
        assertThat(CalculPretBancaire.calculerCapital(BigDecimal.ZERO, BigDecimal.ONE, 12, 0, d)
                .valide())
                .isFalse();
        assertThat(CalculPretBancaire.calculerDuree(
                new BigDecimal("100000.00"), new BigDecimal("10.00"),
                new BigDecimal("5.00"), 0, d).valide()).isFalse();
    }
}
