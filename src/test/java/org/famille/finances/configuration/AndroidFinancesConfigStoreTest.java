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

import java.util.List;
import java.util.Optional;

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
                new FinancesConfig.StockageConfig(Optional.of("/tmp/bdd"), Optional.of("/tmp/bkp"),
                        15),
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

    @Test
    public void load_historiqueCorrompuEtOptionalsVides_retombeSurDefautsEtSupprimeCles() {
        final Context context = RuntimeEnvironment.getApplication();
        context.getSharedPreferences("finances_config", android.content.Context.MODE_PRIVATE)
                .edit()
                .putString("base.historique_json", "{pas-du-json")
                .putString("stockage.chemin_bdd", "/ancien/bdd")
                .putString("stockage.chemin_sauvegarde", "/ancien/sauv")
                .commit();

        final FinancesConfig loadedCorrupted = store.load();
        assertThat(loadedCorrupted.base().historique())
                .isEqualTo(FinancesConfig.defaults().base().historique());

        final FinancesConfig cfgSansOptionals = new FinancesConfig(
                new FinancesConfig.StockageConfig(Optional.empty(), Optional.of("   "), 10),
                new FinancesConfig.BaseConfig("base_ok", List.of("base_ok"), 5),
                new FinancesConfig.GraphiquesConfig(5, true, 5, 2020, 2100),
                new FinancesConfig.EditionConfig(true));

        store.save(cfgSansOptionals);
        final android.content.SharedPreferences prefs =
                context.getSharedPreferences("finances_config",
                        android.content.Context.MODE_PRIVATE);
        assertThat(prefs.contains("stockage.chemin_bdd")).isFalse();
        assertThat(prefs.contains("stockage.chemin_sauvegarde")).isFalse();
    }

    @Test

    public void load_historiqueVide_retombeSurDefaut() {
        final Context context = RuntimeEnvironment.getApplication();
        context.getSharedPreferences("finances_config", android.content.Context.MODE_PRIVATE)
                .edit()
                .putString("base.historique_json", "   ")
                .commit();

        assertThat(store.load().base().historique())
                .isEqualTo(FinancesConfig.defaults().base().historique());

    }
}
