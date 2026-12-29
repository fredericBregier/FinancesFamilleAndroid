package org.famille.finances.configuration;

import android.content.Context;

import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class AndroidFinancesConfigStoreTest {

    private AndroidFinancesConfigStore store;

    @Before
    public void setUp() {
        final Context context = RuntimeEnvironment.getApplication();
        store = new AndroidFinancesConfigStore(context, new ObjectMapper());
    }

    @Test
    public void saveEtLoad_persisteConfigurationComplete() {
        final FinancesConfig cfg = new FinancesConfig(
                new FinancesConfig.StockageConfig(Optional.of("/tmp/bdd"), Optional.of("/tmp/bkp"), 15),
                new FinancesConfig.BaseConfig("ma_base", List.of("ma_base", "ancienne"), 5),
                new FinancesConfig.GraphiquesConfig(10, false, 8, 2022, 2080),
                new FinancesConfig.EditionConfig(false));

        store.save(cfg);
        final FinancesConfig loaded = store.load();

        assertThat(loaded.stockage().cheminBdd()).contains("/tmp/bdd");
        assertThat(loaded.stockage().cheminSauvegarde()).contains("/tmp/bkp");
        assertThat(loaded.stockage().maxBackups()).isEqualTo(15);
        assertThat(loaded.base().nomCourant()).isEqualTo("ma_base");
        assertThat(loaded.base().historique()).containsExactly("ma_base", "ancienne");
        assertThat(loaded.graphiques().anneesFutures()).isEqualTo(10);
        assertThat(loaded.graphiques().exclureVirementsDefaut()).isFalse();
        assertThat(loaded.edition().comptesNaturesActif()).isFalse();
    }
}
