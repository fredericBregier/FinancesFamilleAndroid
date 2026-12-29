package org.famille.finances.metier.dto;

import static org.assertj.core.api.Assertions.assertThat;

import org.famille.finances.configuration.ConfigurationFinancesService;
import org.junit.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

public class PerequationTest {

    @Test
    public void transformePerequationEtInteret() {
        final LocalDate d = LocalDate.of(2025, 1, 1);
        final Perequation p = new Perequation(1L, 2L, d, new BigDecimal("100.00"),
                "Ajust", TypeTransaction.PEREQUATION, false);

        final OperationAffichage affP = p.transformePerequation();
        assertThat(affP.idNature()).isEqualTo(
                ConfigurationFinancesService.ID_PEREQUATION_OPERATION);
        assertThat(affP.frequence()).isEqualTo(0);

        final OperationAffichage affI = p.transformeInteret();
        assertThat(affI.idNature()).isEqualTo(ConfigurationFinancesService.ID_INTERETS_OPERATION);
        assertThat(affI.frequence()).isEqualTo(1);
    }
}
