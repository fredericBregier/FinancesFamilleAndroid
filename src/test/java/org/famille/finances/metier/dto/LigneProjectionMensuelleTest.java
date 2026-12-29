package org.famille.finances.metier.dto;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.Test;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.Map;
import java.util.Set;

public class LigneProjectionMensuelleTest {

    @Test
    public void constructeurSimplifie_etMethodesUtilitaire() {
        final YearMonth ym = YearMonth.of(2025, 5);
        final LigneProjectionMensuelle ligne = new LigneProjectionMensuelle(
                ym, Map.of(1L, new BigDecimal("500.00")), new BigDecimal("500.00"));

        assertThat(ligne.mois()).isEqualTo(ym);
        assertThat(ligne.soldePourCompte(1L)).isEqualByComparingTo("500.00");
        assertThat(ligne.soldePourCompte(99L)).isEqualByComparingTo("0.00");
        assertThat(ligne.aPassageNegatif(1L)).isFalse();
        assertThat(ligne.globalPassageNegatif()).isFalse();
    }

    @Test
    public void aPassageNegatif_detecteCompteEtGereNull() {
        final YearMonth ym = YearMonth.of(2025, 6);
        final LigneProjectionMensuelle ligne = new LigneProjectionMensuelle(
                ym, Map.of(), BigDecimal.ZERO, Set.of(2L), true);

        assertThat(ligne.aPassageNegatif(2L)).isTrue();
        assertThat(ligne.aPassageNegatif(3L)).isFalse();
        assertThat(ligne.globalPassageNegatif()).isTrue();

        final LigneProjectionMensuelle ligneNull = new LigneProjectionMensuelle(
                ym, Map.of(), BigDecimal.ZERO, null, false);
        assertThat(ligneNull.aPassageNegatif(2L)).isFalse();
    }
}
