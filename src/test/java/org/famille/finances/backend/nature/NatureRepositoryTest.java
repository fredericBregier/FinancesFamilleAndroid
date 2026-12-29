package org.famille.finances.backend.nature;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import android.database.sqlite.SQLiteDatabase;

import org.famille.finances.backend.SqliteSchemaInitializer;
import org.famille.finances.configuration.ConfigurationFinancesService;
import org.famille.finances.metier.dto.Nature;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.List;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class NatureRepositoryTest {

    private SQLiteDatabase db;
    private NatureRepository repo;

    @Before
    public void setUp() {
        db = SQLiteDatabase.create(null);
        SqliteSchemaInitializer.INSTANCE.ensureInitialized(db);
        repo = new NatureRepository(db);
    }

    @After
    public void tearDown() {
        if (db != null && db.isOpen()) {
            db.close();
        }
    }

    @Test
    public void creerModifierSupprimerNature_fonctionne() {
        final Nature created = repo.creerNature("  Alimentation  ");
        assertThat(created.id()).isGreaterThan(0L);
        assertThat(created.libelle()).isEqualTo("Alimentation");

        repo.mettreAJourNature(created.id(), "Courses");
        final List<Nature> all = repo.listAllNatures();
        assertThat(all).extracting(Nature::libelle).contains("Courses");

        repo.supprimerNature(created.id());
        assertThat(repo.listAllNatures()).extracting(Nature::id).doesNotContain(created.id());
    }

    @Test
    public void creerNature_libelleVideLeveException() {
        assertThatThrownBy(() -> repo.creerNature("   "))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> repo.creerNature(null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    public void modifierOuSupprimerNatureTechnique_leveIllegalStateException() {
        assertThatThrownBy(() -> repo.mettreAJourNature(
                ConfigurationFinancesService.ID_SOLDE_OPERATION, "Hack"))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> repo.supprimerNature(
                ConfigurationFinancesService.ID_VIREMENT_OPERATION))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    public void listNatures_exclutSoldeEtInterets() {
        db.execSQL("INSERT OR IGNORE INTO NatureEntity (id, libelle) VALUES (?, ?)",
                new Object[]{ConfigurationFinancesService.ID_SOLDE_OPERATION, "SOLDE"});
        db.execSQL("INSERT OR IGNORE INTO NatureEntity (id, libelle) VALUES (?, ?)",
                new Object[]{ConfigurationFinancesService.ID_PEREQUATION_OPERATION, "PEREQUATION"});
        db.execSQL("INSERT OR IGNORE INTO NatureEntity (id, libelle) VALUES (?, ?)",
                new Object[]{ConfigurationFinancesService.ID_INTERETS_OPERATION, "INTERETS"});
        db.execSQL("INSERT OR IGNORE INTO NatureEntity (id, libelle) VALUES (?, ?)",
                new Object[]{ConfigurationFinancesService.ID_VIREMENT_OPERATION, "VIREMENT"});

        final List<Nature> natures = repo.listNatures();
        assertThat(natures).extracting(Nature::id)
                .doesNotContain(ConfigurationFinancesService.ID_SOLDE_OPERATION,
                        ConfigurationFinancesService.ID_INTERETS_OPERATION)
                .contains(ConfigurationFinancesService.ID_PEREQUATION_OPERATION,
                        ConfigurationFinancesService.ID_VIREMENT_OPERATION);
    }
}
