package org.famille.finances.backend;

import static org.assertj.core.api.Assertions.assertThat;

import android.database.sqlite.SQLiteDatabase;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ImportJsonTest {

    private SQLiteDatabase db;

    @Before
    public void setUp() {
        db = SQLiteDatabase.create(null);
        SqliteSchemaInitializer.INSTANCE.ensureInitialized(db);
    }

    @After
    public void tearDown() {
        if (db != null && db.isOpen()) {
            db.close();
        }
    }

    @Test
    public void importerDepuisStream_importeComptesNaturesOperationsPerequationsTaux()
            throws Exception {
        final String json = """
                {
                  "comptes": [{"id": 10, "nom": "Courant", "balanceInitial": "100.00", "dateDebut": "2025-01-01", "type": "COURANT"}],
                  "natures": [{"id": 20, "libelle": "Salaire"}],
                  "taux": [{"id": 30, "idCompte": 10, "dateTaux": "2025-01-01", "taux": "2.5"}],
                  "operations": [{"id": 40, "idCompte": 10, "idNature": 20, "label": "Paie", "montant": "2000.00", "typeTransaction": "RECETTE", "typeFrequence": "MENSUEL", "frequence": 1, "debut": "2025-01-01"}],
                  "perequations": [{"id": 50, "idCompte": 10, "date": "2025-02-01", "montantReel": "2100.00", "libelle": "Ajust", "type": "PEREQUATION", "isAutomatique": false}]
                }
                """;

        final ImportJson.ImportReport report = new ImportJson().importerDepuisStream(
                db, new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8)));

        assertThat(report.comptesImported()).isEqualTo(1);
        assertThat(report.naturesImported()).isGreaterThanOrEqualTo(1);
        assertThat(report.tauxImported()).isEqualTo(1);
        assertThat(report.operationsImported()).isEqualTo(1);
        assertThat(report.perequationsImported()).isEqualTo(1);
    }
}
