package org.famille.finances.metier.outils;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.Test;

import java.math.BigDecimal;

public class GestionEurosTest {

    @Test
    public void arrondirEuros_arronditHalfUpEtGereNull() {
        assertThat(GestionEuros.arrondirEuros(null)).isEqualByComparingTo("0.00");
        assertThat(GestionEuros.arrondirEuros(new BigDecimal("12.345"))).isEqualByComparingTo(
                "12.35");
        assertThat(GestionEuros.arrondirEuros(new BigDecimal("12.344"))).isEqualByComparingTo(
                "12.34");
    }

    @Test
    public void formaterGroupesMilliers_etFormaterEuros() {
        assertThat(GestionEuros.formaterGroupesMilliers(null)).isEqualTo("0");
        assertThat(GestionEuros.formaterGroupesMilliers(new BigDecimal("1234567.89")))
                .isEqualTo("1 234 567.89");
        assertThat(GestionEuros.formaterGroupesMilliers(new BigDecimal("-9876")))
                .isEqualTo("-9 876");
        assertThat(GestionEuros.formaterMontant(new BigDecimal("1234.5"))).isEqualTo("1 234.50");
        assertThat(GestionEuros.formaterEuros(new BigDecimal("1234.5"))).isEqualTo("1 234.50 €");
    }
}
