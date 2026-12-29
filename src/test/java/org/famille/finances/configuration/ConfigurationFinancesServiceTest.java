package org.famille.finances.configuration;

import static org.assertj.core.api.Assertions.assertThat;

import android.content.Context;

import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ConfigurationFinancesServiceTest {

    private ConfigurationFinancesService service;

    @Before
    public void setUp() {
        final Context context = RuntimeEnvironment.getApplication();
        context.getSharedPreferences("finances_config", android.content.Context.MODE_PRIVATE)
                .edit()
                .clear()
                .commit();
        final AndroidFinancesConfigStore store =
                new AndroidFinancesConfigStore(context, new ObjectMapper());
        service = new ConfigurationFinancesService(context, store);
    }

    @Test
    public void settersEtGetters_mettentAJourLaConfiguration() {
        service.setMaxBackups(20);
        assertThat(service.getMaxBackups()).isEqualTo(20);

        service.setEditionComptesNaturesActif(false);
        assertThat(service.isEditionComptesNaturesActif()).isFalse();

        assertThat(service.getNomBaseCourant()).isNotBlank();
        assertThat(service.getHistoriqueBases()).isNotEmpty();
        assertThat(service.nomFichierSqliteCourant()).endsWith(".db");
        assertThat(service.dossierBdd()).isNotNull();
        assertThat(service.dossierSauvegardes()).isNotNull();
    }

    @Test
    public void bornesEtNormalisation_appliquentLesGardeFousAttendus() {
        service.setMaxBackups(0);
        assertThat(service.getMaxBackups()).isEqualTo(
                ConfigurationFinancesService.MIN_SAUVEGARDES_AUTO);

        service.setMaxBackups(999);
        assertThat(service.getMaxBackups()).isEqualTo(
                ConfigurationFinancesService.MAX_SAUVEGARDES_AUTO);

        assertThat(service.getAnneesFutures())
                .isGreaterThanOrEqualTo(ConfigurationFinancesService.MIN_ANNEES_FUTURES);
        assertThat(service.getProjectionAnnees())
                .isGreaterThanOrEqualTo(ConfigurationFinancesService.MIN_PROJECTION_ANNEES);
        assertThat(service.getMinAnneeProjection())
                .isGreaterThanOrEqualTo(ConfigurationFinancesService.ANNEE_2000);
        assertThat(service.getMaxAnneeProjection())
                .isGreaterThanOrEqualTo(service.getMinAnneeProjection()
                        + ConfigurationFinancesService.MIN_ECART_PROJECTION);
    }

    @Test
    public void chargerDepuisStore_dedoublonneEtTronqueHistoriqueEtNettoieNomFichier() {
        final Context context = RuntimeEnvironment.getApplication();
        final AndroidFinancesConfigStore store =
                new AndroidFinancesConfigStore(context, new ObjectMapper());
        final FinancesConfig cfg = new FinancesConfig(
                new FinancesConfig.StockageConfig(java.util.Optional.empty(),
                        java.util.Optional.empty(), 10),
                new FinancesConfig.BaseConfig(
                        "   ",
                        java.util.List.of(
                                ConfigurationFinancesService.BASE_NOM_FINANCES,
                                "base_a",
                                "base_a",
                                "base_b",
                                "base_c",
                                "base_d"),
                        3),
                new FinancesConfig.GraphiquesConfig(5, true, 5, 2020, 2100),
                new FinancesConfig.EditionConfig(true));
        store.save(cfg);

        service.chargerDepuisStore();

        assertThat(service.getNomBaseCourant())
                .isEqualTo(ConfigurationFinancesService.BASE_NOM_FINANCES);
        assertThat(service.getHistoriqueBases()).hasSize(3);
        assertThat(service.getHistoriqueBases().get(0))
                .isEqualTo(ConfigurationFinancesService.BASE_NOM_FINANCES);
        assertThat(service.isEditionComptesNaturesActif()).isTrue();
        assertThat(service.nomFichierSqliteCourant())
                .doesNotContain("/")
                .endsWith(".db");
    }
}
