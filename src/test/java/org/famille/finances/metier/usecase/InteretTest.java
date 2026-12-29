package org.famille.finances.metier.usecase;

import org.famille.finances.metier.dto.Compte;
import org.famille.finances.metier.dto.TauxInteret;
import org.famille.finances.metier.dto.TypeCompte;
import org.junit.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
import java.util.TreeMap;

import static org.assertj.core.api.Assertions.assertThat;

public class InteretTest {

    private final Interet interet = new Interet();

    @Test
    public void calculInteretQuinzaine_livret() {
        final LocalDate d1 = LocalDate.of(2025, 1, 1);
        final Compte livret = new Compte(1L, "Livret", new BigDecimal("1000.00"),
                d1, TypeCompte.LIVRET,
                new TreeMap<>(Map.of(d1, new TauxInteret(1L, 1L, d1, new BigDecimal("24.00")))));

        // 1000 * 24% / 24 quinzaines = 10.00
        assertThat(interet.calculInteretQuinzaine(livret, new BigDecimal("1000.00"), d1))
                .isEqualByComparingTo("10.00");
    }

    @Test
    public void calculInteretQuinzaine_horsQuinzaineOuBalanceNullRetourneZero() {
        final LocalDate d = LocalDate.of(2025, 1, 10);
        final Compte livret = new Compte(1L, "Livret", new BigDecimal("1000.00"),
                LocalDate.of(2025, 1, 1), TypeCompte.LIVRET, new TreeMap<>());

        assertThat(interet.calculInteretQuinzaine(livret, new BigDecimal("1000.00"), d))
                .isEqualByComparingTo("0.00");
        assertThat(interet.calculInteretQuinzaine(livret, null, LocalDate.of(2025, 1, 1)))
                .isEqualByComparingTo("0.00");
    }
}
