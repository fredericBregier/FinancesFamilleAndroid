package org.famille.finances.metier.usecase;

import org.junit.Test;

import static org.assertj.core.api.Assertions.assertThat;

public class CalculPretBancaireModeTest {

    @Test
    public void modeCalculPret_exposeDesLibellesNonVides() {
        for (CalculPretBancaire.ModeCalculPret mode : CalculPretBancaire.ModeCalculPret.values()) {
            assertThat(mode.libelle()).isNotBlank();
        }
        assertThat(CalculPretBancaire.ModeCalculPret.values()).isNotEmpty();
    }
}
