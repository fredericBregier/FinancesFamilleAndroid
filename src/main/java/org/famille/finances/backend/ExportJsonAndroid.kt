package org.famille.finances.backend

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant

object ExportJsonAndroid {

    fun exportToJson(context: Context): String {
        val appContext = context.applicationContext
        val configService = FinancesContainer.initConfig(appContext)
        val dbFileName = configService.nomFichierSqliteCourant()

        val db = appContext.openOrCreateDatabase(dbFileName, Context.MODE_PRIVATE, null)
        return try {
            SqliteSchemaInitializer.ensureInitialized(db)
            exportFromDatabase(db)
        } finally {
            db.close()
        }
    }

    fun exportFromDatabase(db: SQLiteDatabase): String {
        val root = JSONObject()
        root.put("formatVersion", 1)
        root.put("exportedAt", Instant.now().toString())
        root.put("source", "android-sqlite")

        root.put("natures", queryNatures(db))
        root.put("comptes", queryComptes(db))
        root.put("taux", queryTaux(db))
        root.put("operations", queryOperations(db))
        root.put("perequations", queryPerequations(db))

        return root.toString(2)
    }

    private fun queryNatures(db: SQLiteDatabase): JSONArray {
        val arr = JSONArray()
        db.rawQuery("SELECT id, libelle FROM NatureEntity ORDER BY id ASC", null).use { c ->
            while (c.moveToNext()) {
                arr.put(
                    JSONObject().put("id", c.getLong(0)).put("libelle", c.getString(1) ?: "")
                )
            }
        }
        return arr
    }

    private fun queryComptes(db: SQLiteDatabase): JSONArray {
        val arr = JSONArray()
        db.rawQuery(
            "SELECT id, nom, balanceInitial, dateDebut, type FROM CompteEntity ORDER BY id ASC",
            null
        ).use { c ->
            while (c.moveToNext()) {
                arr.put(
                    JSONObject().put("id", c.getLong(0)).put("nom", c.getString(1) ?: "")
                        .put("balanceInitial", c.getString(2) ?: "0")
                        .put("dateDebut", c.getString(3)).put("type", c.getInt(4))
                )
            }
        }
        return arr
    }

    private fun queryTaux(db: SQLiteDatabase): JSONArray {
        val arr = JSONArray()
        db.rawQuery(
            "SELECT id, idcompte, dateTaux, taux FROM TauxEntity ORDER BY id ASC", null
        ).use { c ->
            while (c.moveToNext()) {
                arr.put(
                    JSONObject().put("id", c.getLong(0)).put("idCompte", c.getLong(1))
                        .put("dateTaux", c.getString(2)).put("taux", c.getString(3) ?: "0")
                )
            }
        }
        return arr
    }

    private fun queryOperations(db: SQLiteDatabase): JSONArray {
        val arr = JSONArray()
        val hasVirement = hasColumn(db, "OperationEntity", "virement")
        val sql = if (hasVirement) {
            "SELECT id, idcompte, idnature, label, montant, typeTransaction, typeFrequence, frequence, debut, fin, virement FROM OperationEntity ORDER BY id ASC"
        } else {
            "SELECT id, idcompte, idnature, label, montant, typeTransaction, typeFrequence, frequence, debut, fin, NULL FROM OperationEntity ORDER BY id ASC"
        }
        db.rawQuery(sql, null).use { c ->
            while (c.moveToNext()) {
                arr.put(
                    JSONObject().put("id", c.getLong(0)).put("idCompte", c.getLong(1))
                        .put("idNature", c.getLong(2)).put("label", c.getString(3) ?: "")
                        .put("montant", c.getString(4) ?: "0").put("typeTransaction", c.getInt(5))
                        .put("typeFrequence", c.getInt(6)).put("frequence", c.getInt(7))
                        .put("debut", c.getString(8)).put("fin", c.getString(9))
                        .put("virement", c.getString(10))
                )
            }
        }
        return arr
    }

    private fun queryPerequations(db: SQLiteDatabase): JSONArray {
        val arr = JSONArray()
        db.rawQuery(
            "SELECT id, idcompte, date, montantReel, libelle, type, isAutomatique FROM PerequationEntity WHERE COALESCE(isAutomatique, 0) = 0 ORDER BY id ASC",
            null
        ).use { c ->
            while (c.moveToNext()) {
                arr.put(
                    JSONObject().put("id", c.getLong(0)).put("idCompte", c.getLong(1))
                        .put("date", c.getString(2)).put("montantReel", c.getString(3) ?: "0")
                        .put("libelle", c.getString(4) ?: "").put("type", c.getInt(5))
                        .put("isAutomatique", c.getInt(6) != 0)
                )
            }
        }
        return arr
    }

    private fun hasColumn(db: SQLiteDatabase, table: String, column: String): Boolean {
        db.rawQuery("PRAGMA table_info($table);", null).use { cursor ->
            val nameIdx = cursor.getColumnIndex("name")
            while (cursor.moveToNext()) {
                if (nameIdx >= 0 && cursor.getString(nameIdx).equals(column, ignoreCase = true)) {
                    return true
                }
            }
        }
        return false
    }
}