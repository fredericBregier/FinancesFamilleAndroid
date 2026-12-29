package org.famille.finances.metier.usecase;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.Test;

public class CalculPretBancaireModeTest {

    @Test
    public void modeCalculPret_exposeDesLibellesNonVides() {
        for (final CalculPretBancaire.ModeCalculPret mode :
                CalculPretBancaire.ModeCalculPret.values()) {
            assertThat(mode.libelle()).isNotBlank();
        }
        assertThat(CalculPretBancaire.ModeCalculPret.values()).isNotEmpty();
    }
}
