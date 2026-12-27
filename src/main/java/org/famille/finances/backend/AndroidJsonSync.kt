package org.famille.finances.backend

import android.content.Context
import java.io.InputStream

object AndroidJsonSync {

    fun importFromStream(
        context: Context, inputStream: InputStream
    ): ImportJson.ImportReport {
        val appContext = context.applicationContext
        val configService = FinancesContainer.initConfig(appContext)
        val dbFileName = configService.nomFichierSqliteCourant()

        val db = appContext.openOrCreateDatabase(dbFileName, Context.MODE_PRIVATE, null)
        return try {
            SqliteSchemaInitializer.ensureInitialized(db)
            ImportJson().importerDepuisStream(db, inputStream)
        } finally {
            db.close()
        }
    }
}