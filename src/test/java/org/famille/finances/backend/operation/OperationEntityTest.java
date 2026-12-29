package org.famille.finances.backend.operation;

import org.famille.finances.metier.dto.TypeFrequence;
import org.famille.finances.metier.dto.TypeTransaction;
import org.junit.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

public class OperationEntityTest {

    @Test
    public void gettersSetters_fonctionnentEtArrondissentMontant() {
        final LocalDate debut = LocalDate.of(2025, 1, 1);
        final LocalDate fin = LocalDate.of(2025, 12, 31);
        final UUID virement = UUID.randomUUID();

        final OperationEntity entity = new OperationEntity()
                .setId(1L)
                .setIdCompte(2L)
                .setIdNature(3L)
                .setLabel("Loyer")
                .setMontant(new BigDecimal("950.125"))
                .setTypeTransaction(TypeTransaction.DEPENSE)
                .setTypeFrequence(TypeFrequence.MENSUEL)
                .setFrequence(1)
                .setDebut(debut)
                .setFin(fin)
                .setVirement(virement);

        assertThat(entity.getId()).isEqualTo(1L);
        assertThat(entity.getIdCompte()).isEqualTo(2L);
        assertThat(entity.getIdNature()).isEqualTo(3L);
        assertThat(entity.getLabel()).isEqualTo("Loyer");
        assertThat(entity.getMontant()).isEqualByComparingTo("950.13");
        assertThat(entity.getTypeTransaction()).isEqualTo(TypeTransaction.DEPENSE);
        assertThat(entity.getTypeFrequence()).isEqualTo(TypeFrequence.MENSUEL);
        assertThat(entity.getFrequence()).isEqualTo(1);
        assertThat(entity.getDebut()).isEqualTo(debut);
        assertThat(entity.getFin()).isEqualTo(fin);
        assertThat(entity.getVirement()).isEqualTo(virement);
    }

    @Test
    public void setMontantNull_metAZero() {
        final OperationEntity entity = new OperationEntity().setMontant(null);
        assertThat(entity.getMontant()).isEqualByComparingTo("0");
    }
}
