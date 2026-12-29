package org.famille.finances.backend.compte;

import static org.assertj.core.api.Assertions.assertThat;

import org.famille.finances.metier.dto.TauxInteret;
import org.junit.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

public class TauxEntityTest {

    @Test
    public void gettersSettersEtToDto_fonctionnent() {
        final LocalDate date = LocalDate.of(2025, 2, 1);
        final TauxEntity entity = new TauxEntity()
                .setId(1L)
                .setIdCompte(2L)
                .setDateTaux(date)
                .setTaux(new BigDecimal("3.00"));

        assertThat(entity.getId()).isEqualTo(1L);
        assertThat(entity.getIdCompte()).isEqualTo(2L);
        assertThat(entity.getDateTaux()).isEqualTo(date);
        assertThat(entity.getTaux()).isEqualByComparingTo("3.00");

        final TauxInteret dto = entity.toDto();
        assertThat(dto.id()).isEqualTo(1L);
        assertThat(dto.idCompte()).isEqualTo(2L);
        assertThat(dto.dateTaux()).isEqualTo(date);
        assertThat(dto.taux()).isEqualByComparingTo("3.00");
    }
}
