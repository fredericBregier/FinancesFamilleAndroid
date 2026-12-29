package org.famille.finances.configuration;

import android.content.Context;

import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import static org.assertj.core.api.Assertions.assertThat;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ConfigurationFinancesServiceTest {

    private ConfigurationFinancesService service;

    @Before
    public void setUp() {
        final Context context = RuntimeEnvironment.getApplication();
        final AndroidFinancesConfigStore store = new AndroidFinancesConfigStore(context, new ObjectMapper());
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
}
