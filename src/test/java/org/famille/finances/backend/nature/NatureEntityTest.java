package org.famille.finances.backend.nature;

import static org.assertj.core.api.Assertions.assertThat;

import org.famille.finances.metier.dto.Nature;
import org.junit.Test;

public class NatureEntityTest {

    @Test
    public void gettersSettersEtToDto_fonctionnent() {
        final NatureEntity entity = new NatureEntity()
                .setId(7L)
                .setLibelle("Alimentation");

        assertThat(entity.getId()).isEqualTo(7L);
        assertThat(entity.getLibelle()).isEqualTo("Alimentation");

        final Nature dto = entity.toDto();
        assertThat(dto.id()).isEqualTo(7L);
        assertThat(dto.libelle()).isEqualTo("Alimentation");
    }
}
