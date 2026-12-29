package org.famille.finances.backend.perequation;

import org.famille.finances.metier.dto.TypeTransaction;
import org.junit.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

public class PerequationEntityTest {

    @Test
    public void gettersSetters_fonctionnentEtArrondissentMontant() {
        final LocalDate date = LocalDate.of(2025, 3, 1);
        final PerequationEntity entity = new PerequationEntity()
                .setId(5L)
                .setIdCompte(10L)
                .setDate(date)
                .setMontantReel(new BigDecimal("100.555"))
                .setLibelle("Ajustement")
                .setType(TypeTransaction.PEREQUATION)
                .setAutomatique(true);

        assertThat(entity.getId()).isEqualTo(5L);
        assertThat(entity.getIdCompte()).isEqualTo(10L);
        assertThat(entity.getDate()).isEqualTo(date);
        assertThat(entity.getMontantReel()).isEqualByComparingTo("100.56");
        assertThat(entity.getLibelle()).isEqualTo("Ajustement");
        assertThat(entity.getType()).isEqualTo(TypeTransaction.PEREQUATION);
        assertThat(entity.isAutomatique()).isTrue();
    }

    @Test
    public void setMontantReelNull_metAZero() {
        final PerequationEntity entity = new PerequationEntity().setMontantReel(null);
        assertThat(entity.getMontantReel()).isEqualByComparingTo("0");
    }
}
