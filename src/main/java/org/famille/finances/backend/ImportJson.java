package org.famille.finances.backend;

import android.content.ContentValues;
import android.database.sqlite.SQLiteDatabase;

import org.famille.finances.configuration.ConfigurationFinancesService;
import org.famille.finances.metier.dto.TypeCompte;
import org.famille.finances.metier.dto.TypeFrequence;
import org.famille.finances.metier.dto.TypeTransaction;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

public class ImportJson {

    private static void assurerNaturesTechniquesSansTx(final SQLiteDatabase db) {
        final Object[][] natures =
                {{ConfigurationFinancesService.ID_SOLDE_OPERATION, "SOLDE DE DEBUT DE MOIS"},
                        {ConfigurationFinancesService.ID_PEREQUATION_OPERATION, "PEREQUATION"},
                        {ConfigurationFinancesService.ID_INTERETS_OPERATION, "INTERETS"},
                        {ConfigurationFinancesService.ID_VIREMENT_OPERATION, "VIREMENT"}};
        for (final Object[] row : natures) {
            db.execSQL("INSERT OR IGNORE INTO NatureEntity (id, libelle) VALUES (?, ?)",
                    new Object[]{row[0], row[1]});
        }
    }

    private static String optNullableString(final JSONObject obj, final String key,
                                            final String fallback) {
        if (!obj.has(key) || obj.isNull(key)) {
            return fallback;
        }
        return obj.optString(key, fallback);
    }

    private static int parseTypeCompteOrdinal(final JSONObject obj, final String key) {
        final String raw = optNullableString(obj, key, null);
        if (raw == null || raw.isBlank()) {
            return TypeCompte.COURANT.ordinal();
        }
        try {
            final int val = Integer.parseInt(raw.trim());
            return clampOrdinal(val, TypeCompte.COURANT.ordinal());
        } catch (final NumberFormatException ignored) {
            try {
                return TypeCompte.valueOf(raw.trim().toUpperCase(Locale.ROOT)).ordinal();
            } catch (final IllegalArgumentException ex) {
                return TypeCompte.COURANT.ordinal();
            }
        }
    }

    private static int parseTypeTransactionOrdinal(final JSONObject obj, final String key,
                                                   final TypeTransaction fallback) {
        final String raw = optNullableString(obj, key, null);
        if (raw == null || raw.isBlank()) {
            return fallback.ordinal();
        }
        try {
            final int val = Integer.parseInt(raw.trim());
            return clampOrdinal(val, fallback.ordinal());
        } catch (final NumberFormatException ignored) {
            try {
                return TypeTransaction.valueOf(raw.trim().toUpperCase(Locale.ROOT)).ordinal();
            } catch (final IllegalArgumentException ex) {
                return fallback.ordinal();
            }
        }
    }

    private static int parseTypeFrequenceOrdinal(final JSONObject obj, final String key) {
        final String raw = optNullableString(obj, key, null);
        if (raw == null || raw.isBlank()) {
            return TypeFrequence.UNIQUE.ordinal();
        }
        try {
            final int val = Integer.parseInt(raw.trim());
            return clampOrdinal(val, TypeFrequence.UNIQUE.ordinal());
        } catch (final NumberFormatException ignored) {
            try {
                return TypeFrequence.valueOf(raw.trim().toUpperCase(Locale.ROOT)).ordinal();
            } catch (final IllegalArgumentException ex) {
                return TypeFrequence.UNIQUE.ordinal();
            }
        }
    }

    private static int clampOrdinal(final int value, final int fallback) {
        return (value >= 0 && value <= 3) ? value : fallback;
    }

    public ImportReport importerDepuisStream(final SQLiteDatabase db, final InputStream inputStream,
                                             final boolean remplacerExistant) throws IOException {
        Objects.requireNonNull(db, "db ne doit pas etre null");
        Objects.requireNonNull(inputStream, "inputStream ne doit pas etre null");

        final StringBuilder sb = new StringBuilder(16_384);
        try (final BufferedReader reader = new BufferedReader(
                new InputStreamReader(inputStream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line).append('\n');
            }
        }
        return importerDepuisJson(db, sb.toString(), remplacerExistant);
    }

    public ImportReport importerDepuisJson(final SQLiteDatabase db, final String jsonContent,
                                           final boolean remplacerExistant) {
        Objects.requireNonNull(db, "db ne doit pas etre null");
        Objects.requireNonNull(jsonContent, "jsonContent ne doit pas etre null");

        final JSONObject root;
        try {
            root = new JSONObject(jsonContent);
        } catch (final JSONException e) {
            throw new IllegalArgumentException("JSON d'import invalide", e);
        }

        final JSONArray naturesArray = root.optJSONArray("natures");
        final JSONArray comptesArray = root.optJSONArray("comptes");
        final JSONArray tauxArray = root.optJSONArray("taux");
        final JSONArray operationsArray = root.optJSONArray("operations");
        final JSONArray perequationsArray = root.optJSONArray("perequations");

        int naturesCount = 0;
        int comptesCount = 0;
        int tauxCount = 0;
        int operationsCount = 0;
        int perequationsCount = 0;

        final Map<Long, Long> compteIdMap = new HashMap<>();
        final Map<Long, Long> natureIdMap = new HashMap<>();

        db.execSQL("PRAGMA foreign_keys = ON;");
        db.beginTransaction();
        try {
            if (remplacerExistant) {
                db.delete("PerequationEntity", null, null);
                db.delete("OperationEntity", null, null);
                db.delete("TauxEntity", null, null);
                db.delete("CompteEntity", null, null);
                db.delete("NatureEntity", null, null);
            }

            // 1. Natures techniques garanties
            assurerNaturesTechniquesSansTx(db);
            natureIdMap.put(ConfigurationFinancesService.ID_SOLDE_OPERATION,
                    ConfigurationFinancesService.ID_SOLDE_OPERATION);
            natureIdMap.put(ConfigurationFinancesService.ID_PEREQUATION_OPERATION,
                    ConfigurationFinancesService.ID_PEREQUATION_OPERATION);
            natureIdMap.put(ConfigurationFinancesService.ID_INTERETS_OPERATION,
                    ConfigurationFinancesService.ID_INTERETS_OPERATION);
            natureIdMap.put(ConfigurationFinancesService.ID_VIREMENT_OPERATION,
                    ConfigurationFinancesService.ID_VIREMENT_OPERATION);

            if (naturesArray != null) {
                final java.util.Map<String, Long> libelleToId = new HashMap<>();
                try (final android.database.Cursor cur = db.rawQuery(
                        "SELECT id, libelle FROM NatureEntity", null)) {
                    while (cur.moveToNext()) {
                        final long existingId = cur.getLong(0);
                        final String existingLib = cur.getString(1);
                        if (existingLib != null) {
                            libelleToId.putIfAbsent(
                                    existingLib.trim().toLowerCase(java.util.Locale.ROOT),
                                    existingId);
                        }
                    }
                }
                for (int i = 0; i < naturesArray.length(); i++) {
                    final JSONObject obj = naturesArray.getJSONObject(i);
                    final long oldId = obj.getLong("id");
                    final String libelle = obj.optString("libelle", "").trim();
                    final String key = libelle.toLowerCase(java.util.Locale.ROOT);

                    if (oldId >= 1L && oldId <= 4L) {
                        natureIdMap.put(oldId, oldId);
                        continue;
                    }
                    final Long existingId = libelleToId.get(key);
                    if (existingId != null) {
                        natureIdMap.put(oldId, existingId);
                        continue;
                    }

                    final ContentValues cv = new ContentValues();
                    cv.put("libelle", libelle);
                    final long newId = db.insertOrThrow("NatureEntity", null, cv);
                    libelleToId.put(key, newId);
                    natureIdMap.put(oldId, newId);
                    naturesCount++;
                }
            }

            // 2. Comptes
            if (comptesArray != null) {
                for (int i = 0; i < comptesArray.length(); i++) {
                    final JSONObject obj = comptesArray.getJSONObject(i);
                    final long oldId = obj.getLong("id");
                    final ContentValues cv = new ContentValues();
                    cv.put("nom", obj.optString("nom", ""));
                    cv.put("balanceInitial", optNullableString(obj, "balanceInitial", "0"));
                    cv.put("dateDebut", optNullableString(obj, "dateDebut", null));
                    cv.put("type", parseTypeCompteOrdinal(obj, "type"));
                    final long newId = db.insertOrThrow("CompteEntity", null, cv);
                    compteIdMap.put(oldId, newId);
                    comptesCount++;
                }
            }

            // 3. Taux
            if (tauxArray != null) {
                for (int i = 0; i < tauxArray.length(); i++) {
                    final JSONObject obj = tauxArray.getJSONObject(i);
                    final long oldCompteId = obj.getLong("idCompte");
                    final Long mappedCompteId = compteIdMap.get(oldCompteId);
                    if (mappedCompteId == null) {
                        continue;
                    }
                    final ContentValues cv = new ContentValues();
                    cv.put("idcompte", mappedCompteId);
                    cv.put("dateTaux", optNullableString(obj, "dateTaux", null));
                    cv.put("taux", optNullableString(obj, "taux", "0"));
                    db.insertOrThrow("TauxEntity", null, cv);
                    tauxCount++;
                }
            }

            // 4. Operations
            if (operationsArray != null) {
                for (int i = 0; i < operationsArray.length(); i++) {
                    final JSONObject obj = operationsArray.getJSONObject(i);
                    final long oldCompteId = obj.getLong("idCompte");
                    final Long mappedCompteId = compteIdMap.get(oldCompteId);
                    if (mappedCompteId == null) {
                        continue;
                    }
                    final long oldNatureId = obj.getLong("idNature");
                    final long mappedNatureId = natureIdMap.getOrDefault(oldNatureId,
                            ConfigurationFinancesService.ID_PEREQUATION_OPERATION);

                    final ContentValues cv = new ContentValues();
                    cv.put("idcompte", mappedCompteId);
                    cv.put("idnature", mappedNatureId);
                    cv.put("label", optNullableString(obj, "label", ""));
                    cv.put("montant", optNullableString(obj, "montant", "0"));
                    cv.put("typeTransaction", parseTypeTransactionOrdinal(obj, "typeTransaction",
                            TypeTransaction.DEPENSE));
                    cv.put("typeFrequence", parseTypeFrequenceOrdinal(obj, "typeFrequence"));
                    cv.put("frequence", obj.optInt("frequence", 1));
                    cv.put("debut", optNullableString(obj, "debut", null));
                    cv.put("fin", optNullableString(obj, "fin", null));
                    cv.put("virement", optNullableString(obj, "virement", null));
                    db.insertOrThrow("OperationEntity", null, cv);
                    operationsCount++;
                }
            }

            // 5. Perequations
            if (perequationsArray != null) {
                for (int i = 0; i < perequationsArray.length(); i++) {
                    final JSONObject obj = perequationsArray.getJSONObject(i);
                    final long oldCompteId = obj.getLong("idCompte");
                    final Long mappedCompteId = compteIdMap.get(oldCompteId);
                    if (mappedCompteId == null) {
                        continue;
                    }
                    final ContentValues cv = new ContentValues();
                    cv.put("idcompte", mappedCompteId);
                    cv.put("date", optNullableString(obj, "date", null));
                    cv.put("montantReel", optNullableString(obj, "montantReel", "0"));
                    cv.put("libelle", optNullableString(obj, "libelle", ""));
                    cv.put("type",
                            parseTypeTransactionOrdinal(obj, "type", TypeTransaction.PEREQUATION));
                    cv.put("isAutomatique", obj.optBoolean("isAutomatique", false) ? 1 : 0);
                    db.insertOrThrow("PerequationEntity", null, cv);
                    perequationsCount++;
                }
            }

            db.setTransactionSuccessful();
        } catch (final JSONException e) {
            throw new IllegalArgumentException("Erreur de lecture des donnees JSON", e);
        } finally {
            db.endTransaction();
        }

        return new ImportReport(naturesCount, comptesCount, tauxCount, operationsCount,
                perequationsCount);
    }

    public record ImportReport(int naturesImported, int comptesImported, int tauxImported,
                               int operationsImported, int perequationsImported) {
    }
}