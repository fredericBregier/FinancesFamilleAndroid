package org.famille.finances.android

import android.app.Application
import android.database.sqlite.SQLiteDatabase
import org.famille.finances.backend.FinancesContainer
import org.famille.finances.backend.SqliteSchemaInitializer

class FinancesApplication : Application() {

    private var database: SQLiteDatabase? = null

    override fun onCreate() {
        super.onCreate()

        val configService = FinancesContainer.initConfig(this)
        val nomFichier = configService.nomFichierSqliteCourant()

        val db = openOrCreateDatabase(nomFichier, MODE_PRIVATE, null)
        SqliteSchemaInitializer.ensureInitialized(db)

        database = db
        FinancesContainer.init(this, db)
    }

    override fun onTerminate() {
        database?.close()
        database = null
        super.onTerminate()
    }
}