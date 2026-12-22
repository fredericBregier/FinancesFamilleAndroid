package org.famille.finances.backend

import android.database.sqlite.SQLiteDatabase
import androidx.core.database.sqlite.transaction

object SqliteSchemaInitializer {

    private const val TABLE_META = "SchemaMigrationHistory"

    fun ensureInitialized(db: SQLiteDatabase) {
        db.execSQL("PRAGMA foreign_keys = ON;")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_META (
                version TEXT PRIMARY KEY NOT NULL,
                applied_at TEXT NOT NULL DEFAULT (datetime('now'))
            );
            """.trimIndent()
        )

        applyMigration(db, "V1.0.0") {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS CompteEntity (
                    id INTEGER PRIMARY KEY NOT NULL,
                    balanceInitial NUMERIC NOT NULL,
                    dateDebut TEXT NOT NULL,
                    type INTEGER NOT NULL CHECK (type BETWEEN 0 AND 3),
                    nom TEXT
                );
                """.trimIndent()
            )

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS NatureEntity (
                    id INTEGER PRIMARY KEY NOT NULL,
                    libelle TEXT NOT NULL
                );
                """.trimIndent()
            )

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS OperationEntity (
                    id INTEGER PRIMARY KEY NOT NULL,
                    idcompte INTEGER NOT NULL REFERENCES CompteEntity(id) ON DELETE CASCADE,
                    idnature INTEGER NOT NULL REFERENCES NatureEntity(id) ON DELETE CASCADE,
                    debut TEXT,
                    fin TEXT,
                    frequence INTEGER NOT NULL,
                    montant NUMERIC NOT NULL,
                    typeFrequence INTEGER NOT NULL CHECK (typeFrequence BETWEEN 0 AND 3),
                    typeTransaction INTEGER NOT NULL CHECK (typeTransaction BETWEEN 0 AND 3),
                    label TEXT
                );
                """.trimIndent()
            )

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS PerequationEntity (
                    id INTEGER PRIMARY KEY NOT NULL,
                    idcompte INTEGER NOT NULL REFERENCES CompteEntity(id) ON DELETE CASCADE,
                    date TEXT NOT NULL,
                    isAutomatique INTEGER NOT NULL,
                    montantReel NUMERIC NOT NULL,
                    type INTEGER NOT NULL CHECK (type BETWEEN 0 AND 3),
                    libelle TEXT
                );
                """.trimIndent()
            )

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS TauxEntity (
                    id INTEGER PRIMARY KEY NOT NULL,
                    idcompte INTEGER NOT NULL REFERENCES CompteEntity(id) ON DELETE CASCADE,
                    dateTaux TEXT NOT NULL,
                    taux NUMERIC NOT NULL
                );
                """.trimIndent()
            )

            db.execSQL(
                "INSERT OR IGNORE INTO NatureEntity (id, libelle) VALUES (1, 'SOLDE DE DEBUT DE MOIS');"
            )
            db.execSQL(
                "INSERT OR IGNORE INTO NatureEntity (id, libelle) VALUES (2, 'PEREQUATION');"
            )
            db.execSQL("INSERT OR IGNORE INTO NatureEntity (id, libelle) VALUES (3, 'INTERETS');")


        }

        applyMigration(db, "V1.2026.12.07.183026") {
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS idx_operations_idcompte_debut ON OperationEntity (idcompte, debut);"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS idx_operations_idnature_debut ON OperationEntity (idnature, debut);"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS idx_perequations_idcompte_type_date ON PerequationEntity (idcompte, type, date);"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS idx_taux_idcompte_date ON TauxEntity (idcompte, dateTaux);"
            )
        }

        applyMigration(db, "V1.2026.12.09.151200") {
            if (!hasColumn(db, "OperationEntity", "virement")) {
                db.execSQL("ALTER TABLE OperationEntity ADD COLUMN virement TEXT;")
            }
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS idx_operations_virement ON OperationEntity (virement);"
            )
            // Nature 4 (VIREMENT) référencée par VirementService / StatistiquesDepensesNatureService
            db.execSQL("INSERT OR IGNORE INTO NatureEntity (id, libelle) VALUES (4, 'VIREMENT');")
        }

        seedDefaultNatures(db)
    }

    private fun applyMigration(db: SQLiteDatabase, version: String, block: () -> Unit) {
        val alreadyApplied = db.rawQuery(
            "SELECT 1 FROM $TABLE_META WHERE version = ? LIMIT 1", arrayOf(version)
        ).use { it.moveToFirst() }

        if (alreadyApplied) return

        db.transaction {
            block()
            execSQL("INSERT INTO $TABLE_META (version) VALUES (?);", arrayOf(version))
        }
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

    fun seedDefaultNatures(db: SQLiteDatabase) {
        val defaults = listOf(
            1L to "SOLDE DE DEBUT DE MOIS", 2L to "PEREQUATION", 3L to "INTERETS", 4L to "VIREMENT"
        )

        db.transaction {
            for ([id, libelle] in defaults) {
                execSQL(
                    "INSERT OR IGNORE INTO NatureEntity (id, libelle) VALUES (?, ?);",
                    arrayOf<Any>(id, libelle)
                )
            }
        }
    }
}