package org.famille.finances.metier.dto;

import org.junit.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

public class ResultatDeltaAnnuelTest {

    @Test
    public void record_conserveLesValeurs() {
        final LocalDate date = LocalDate.of(2025, 12, 31);
        final ResultatDeltaAnnuel res = new ResultatDeltaAnnuel(3L, new BigDecimal("42.50"), date);

        assertThat(res.idCompte()).isEqualTo(3L);
        assertThat(res.delta()).isEqualByComparingTo("42.50");
        assertThat(res.dateDerniereCorrection()).isEqualTo(date);
    }
}
