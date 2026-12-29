package org.famille.finances.metier.usecase;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

public class CalculPretBancaireComplementTest {

    @Test
    public void calculerMensualite_tauxZeroEtDiffereEtDatesNull() {
        final CalculPretBancaire.ResultatSimulationPret res =
                CalculPretBancaire.calculerMensualite(
                        new BigDecimal("1200.00"), null, 12, -2, null);

        assertThat(res.valide()).isTrue();
        assertThat(res.decalageMois()).isZero();
        assertThat(res.mensualite()).isEqualByComparingTo("100.00");
        assertThat(res.totalInterets()).isEqualByComparingTo("0.00");
    }

    @Test
    public void calculerCapital_tauxZeroEtDiffere() {
        final CalculPretBancaire.ResultatSimulationPret res =
                CalculPretBancaire.calculerCapital(
                        new BigDecimal("250.00"), BigDecimal.ZERO, 24, 3,
                        LocalDate.of(2025, 1, 1));

        assertThat(res.valide()).isTrue();
        assertThat(res.decalageMois()).isEqualTo(3);
        assertThat(res.capitalEmprunte()).isEqualByComparingTo("6000.00");
    }

    @Test
    public void calculerDuree_tauxZeroEtHorsLimite() {
        final LocalDate d = LocalDate.of(2025, 1, 1);

        final CalculPretBancaire.ResultatSimulationPret zeroTaux =
                CalculPretBancaire.calculerDuree(
                        new BigDecimal("1000.00"), new BigDecimal("100.00"),
                        BigDecimal.ZERO, 0, d);
        assertThat(zeroTaux.valide()).isTrue();
        assertThat(zeroTaux.dureeMois()).isEqualTo(10);

        final CalculPretBancaire.ResultatSimulationPret horsLimite =
                CalculPretBancaire.calculerDuree(
                        new BigDecimal("100000.00"), new BigDecimal("100.00"),
                        new BigDecimal("0.10"), 0, d);
        assertThat(horsLimite.valide()).isFalse();
        assertThat(horsLimite.messageErreur()).contains("600");
    }

    @Test
    public void simulerRestant_casLimitesEtMensualiteInsuffisante() {
        final LocalDate d = LocalDate.of(2025, 6, 1);

        final CalculPretBancaire.EtatPretVivant soldeNul =
                CalculPretBancaire.simulerRestant(null, BigDecimal.ONE, BigDecimal.TEN, null);
        assertThat(soldeNul.mensualiteSuffisante()).isTrue();
        assertThat(soldeNul.nombreVersementsRestants()).isZero();

        final CalculPretBancaire.EtatPretVivant mensNulle =
                CalculPretBancaire.simulerRestant(
                        new BigDecimal("5000.00"), new BigDecimal("2.00"), BigDecimal.ZERO, d);
        assertThat(mensNulle.mensualiteSuffisante()).isFalse();
        assertThat(mensNulle.resteARembourserTotal()).isEqualByComparingTo("5000.00");

        final CalculPretBancaire.EtatPretVivant insuffisante =
                CalculPretBancaire.simulerRestant(
                        new BigDecimal("100000.00"), new BigDecimal("6.00"),
                        new BigDecimal("100.00"), d);
        assertThat(insuffisante.mensualiteSuffisante()).isFalse();

        final CalculPretBancaire.EtatPretVivant nominal =
                CalculPretBancaire.simulerRestant(
                        new BigDecimal("10000.00"), new BigDecimal("3.00"),
                        new BigDecimal("500.00"), d);
        assertThat(nominal.mensualiteSuffisante()).isTrue();
        assertThat(nominal.nombreVersementsRestants()).isGreaterThan(0);
        assertThat(nominal.interetsRestantsEstimes()).isGreaterThan(BigDecimal.ZERO);
    }
}