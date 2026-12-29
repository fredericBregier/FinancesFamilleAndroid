package org.famille.finances.configuration;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.Test;

public class FinancesConfigTest {

    @Test
    public void defaults_initialiseConstantesEtValeursAttendues() {
        final FinancesConfig cfg = FinancesConfig.defaults();

        assertThat(cfg.stockage().cheminBdd()).isEmpty();
        assertThat(cfg.stockage().cheminSauvegarde()).isEmpty();
        assertThat(cfg.stockage().maxBackups())
                .isEqualTo(ConfigurationFinancesService.DEFAUT_SAUVEGARDES_AUTO);

        assertThat(cfg.base().nomCourant())
                .isEqualTo(ConfigurationFinancesService.BASE_NOM_FINANCES);
        assertThat(cfg.base().historique())
                .containsExactly(ConfigurationFinancesService.BASE_NOM_FINANCES);

        assertThat(cfg.graphiques().anneesFutures())
                .isEqualTo(ConfigurationFinancesService.DEFAUT_ANNEES_FUTURES);
        assertThat(cfg.graphiques().exclureVirementsDefaut()).isTrue();
        assertThat(cfg.graphiques().projectionAnnees())
                .isEqualTo(ConfigurationFinancesService.DEFAULT_FUTURE_PROJECTION);
        assertThat(cfg.graphiques().minAnneeProjection())
                .isEqualTo(ConfigurationFinancesService.MINIMUM_ANNEE_PROJECTION);
        assertThat(cfg.graphiques().maxAnneeProjection())
                .isEqualTo(ConfigurationFinancesService.MAXIMUM_ANNEE_PROJECTION);

        assertThat(cfg.edition().comptesNaturesActif()).isTrue();
    }
}
