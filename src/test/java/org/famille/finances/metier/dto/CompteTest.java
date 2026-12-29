package org.famille.finances.metier.dto;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
import java.util.TreeMap;

public class CompteTest {

    @Test
    public void tauxInteret_retourneTauxLePlusRecentOuZero() {
        final LocalDate d1 = LocalDate.of(2025, 1, 1);
        final LocalDate d2 = LocalDate.of(2025, 6, 1);
        final TreeMap<LocalDate, TauxInteret> taux = new TreeMap<>(Map.of(
                d1, new TauxInteret(1L, 1L, d1, new BigDecimal("2.00")),
                d2, new TauxInteret(2L, 1L, d2, new BigDecimal("3.00"))
        ));
        final Compte compte = new Compte(1L, "Livret", new BigDecimal("1000.00"),
                d1, TypeCompte.LIVRET, taux);

        assertThat(compte.tauxInteret(LocalDate.of(2024, 12, 31))).isEqualByComparingTo("0.00");
        assertThat(compte.tauxInteret(LocalDate.of(2025, 3, 15))).isEqualByComparingTo("2.00");
        assertThat(compte.tauxInteret(LocalDate.of(2025, 6, 1))).isEqualByComparingTo("3.00");
        assertThat(compte.tauxInteret(LocalDate.of(2026, 1, 1))).isEqualByComparingTo("3.00");
    }
}
