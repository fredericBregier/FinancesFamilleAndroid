package org.famille.finances.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import android.database.Cursor;

import org.famille.finances.configuration.ConfigurationFinancesService;
import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

public class ImportJsonRobolectricTest extends RobolectricSqliteTestBase {

    private final ImportJson importer = new ImportJson();

    @Test
    public void importerDepuisJson_nominalAvecRemappingEtEnumsTextuels() {
        final String json = """
                {
                  "natures": [
                    { "id": 1, "libelle": "SOLDE DE DEBUT DE MOIS" },
                    { "id": 10, "libelle": "Courses" },
                    { "id": 11, "libelle": "courses" }
                  ],
                  "comptes": [
                    { "id": 100, "nom": "Courant", "balanceInitial": "500.00", "dateDebut": "2025-01-01", "type": "COURANT" }
                  ],
                  "taux": [
                    { "idCompte": 100, "dateTaux": "2025-01-01", "taux": "1.50" },
                    { "idCompte": 999, "dateTaux": "2025-01-01", "taux": "2.00" }
                  ],
                  "operations": [
                    {
                      "idCompte": 100,
                      "idNature": 11,
                      "label": "Supermarche",
                      "montant": "42.50",
                      "typeTransaction": "DEPENSE",
                      "typeFrequence": "MENSUEL",
                      "frequence": 1,
                      "debut": "2025-01-10"
                    },
                    {
                      "idCompte": 100,
                      "idNature": 7777,
                      "label": "NatureInconnue",
                      "montant": "10.00",
                      "typeTransaction": "invalide",
                      "typeFrequence": "99"
                    }
                  ],
                  "perequations": [
                    { "idCompte": 100, "date": "2025-01-31", "montantReel": "447.50", "libelle": "Manuel", "type": "PEREQUATION", "isAutomatique": false },
                    { "idCompte": 100, "date": "2025-01-31", "montantReel": "447.50", "libelle": "Auto", "type": "PEREQUATION", "isAutomatique": true }
                  ]
                }
                """;

        final ImportJson.ImportReport report = importer.importerDepuisJson(db, json);

        assertThat(report.naturesImported()).isEqualTo(1);
        assertThat(report.comptesImported()).isEqualTo(1);
        assertThat(report.tauxImported()).isEqualTo(1);
        assertThat(report.operationsImported()).isEqualTo(2);
        assertThat(report.perequationsImported()).isEqualTo(1);

        try (final Cursor c = db.rawQuery(
                "SELECT idnature FROM OperationEntity WHERE label = 'NatureInconnue'", null)) {
            assertThat(c.moveToFirst()).isTrue();
            assertThat(c.getLong(0)).isEqualTo(
                    ConfigurationFinancesService.ID_PEREQUATION_OPERATION);
        }
    }

    @Test
    public void importerDepuisStream_etJsonInvalide() throws IOException {
        final byte[] bytes = "{\"comptes\":[]}".getBytes(StandardCharsets.UTF_8);
        final ImportJson.ImportReport report =
                importer.importerDepuisStream(db, new ByteArrayInputStream(bytes));
        assertThat(report.comptesImported()).isZero();

        assertThatThrownBy(() -> importer.importerDepuisJson(db, "{not-json"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    public void importerDepuisJson_ignoreOrphelinsEtDatesMalFormeesSansCrash() {
        final String json = """
                {
                  "comptes": [
                    { "id": 100, "nom": "Courant", "balanceInitial": "100.00", "dateDebut": "2025-01-01", "type": "COURANT" }
                  ],
                  "taux": [
                    { "idCompte": 100, "dateTaux": "date-invalide", "taux": "1.00" }
                  ],
                  "operations": [
                    { "idCompte": 9999, "idNature": 1, "label": "Orpheline", "montant": "5.00" }
                  ],
                  "perequations": [
                    { "idCompte": 9999, "date": "2025-01-31", "montantReel": "100.00", "libelle": "Orphelin", "type": "PEREQUATION", "isAutomatique": false }
                  ]
                }
                """;

        final ImportJson.ImportReport report = importer.importerDepuisJson(db, json);

        assertThat(report.comptesImported()).isEqualTo(1);
        assertThat(report.tauxImported()).isEqualTo(1);
        assertThat(report.operationsImported()).isZero();
        assertThat(report.perequationsImported()).isZero();
    }
}