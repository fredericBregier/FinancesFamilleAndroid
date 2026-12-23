package org.famille.finances.backend

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object AndroidJsonBackupManager {

    private const val BACKUP_DIR_NAME = "backups"
    private const val PREFIX = "budget-auto-"
    private const val SUFFIX = ".json"

    fun backupDir(context: Context): File =
        File(context.filesDir, BACKUP_DIR_NAME).apply { mkdirs() }

    fun createAutoBackup(
        context: Context,
        jsonPayload: String,
        keepLast: Int = 10
    ): File {
        val dir = backupDir(context)
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.FRANCE).format(Date())
        val target = File(dir, "$PREFIX$stamp$SUFFIX")
        target.writeText(jsonPayload, Charsets.UTF_8)
        pruneOldBackups(dir, keepLast)
        return target
    }

    fun listBackups(context: Context): List<File> =
        backupDir(context)
            .listFiles { file ->
                file.isFile && file.name.startsWith(PREFIX) && file.name.endsWith(
                    SUFFIX
                )
            }
            ?.sortedByDescending { it.lastModified() }
            ?: emptyList()

    private fun pruneOldBackups(dir: File, keepLast: Int) {
        if (keepLast <= 0) return
        val files = dir
            .listFiles { file ->
                file.isFile && file.name.startsWith(PREFIX) && file.name.endsWith(
                    SUFFIX
                )
            }
            ?.sortedByDescending { it.lastModified() }
            ?: return
        files.drop(keepLast).forEach { it.delete() }
    }

    fun pruneBackups(context: Context, keepLast: Int) {
        pruneOldBackups(backupDir(context), keepLast)
    }
}