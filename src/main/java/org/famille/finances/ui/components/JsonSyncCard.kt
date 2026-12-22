package org.famille.finances.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.famille.finances.backend.ImportJson
import org.json.JSONObject
import java.io.InputStream
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun JsonSyncCard(
    exportJsonProvider: suspend () -> String,
    importJsonStream: suspend (InputStream) -> ImportJson.ImportReport,
    modifier: Modifier = Modifier, onSyncCompleted: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf("Prêt.") }
    var pendingJsonToWrite by remember { mutableStateOf<String?>(null) }
    var pendingExportSummary by remember { mutableStateOf<String?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        val payload = pendingJsonToWrite
        val summary = pendingExportSummary
        pendingJsonToWrite = null
        pendingExportSummary = null
        if (uri == null || payload == null) return@rememberLauncherForActivityResult

        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = payload.toByteArray(StandardCharsets.UTF_8)
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(bytes)
                    } ?: error("Impossible d'ouvrir le flux de sortie")
                    bytes.size
                }
            }
            status = result.fold(onSuccess = { size ->
                val detail = summary?.let { " ($it)" } ?: ""
                "Exporté vers ${uri.lastPathSegment ?: uri} — $size octets$detail."
            }, onFailure = { "Erreur export : ${it.message}" })
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult

        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        importJsonStream(input)
                    } ?: error("Impossible d'ouvrir le fichier sélectionné")
                }
            }
            status = result.fold(onSuccess = { report ->
                onSyncCompleted()
                "Importé : ${report.naturesImported} natures, " + "${report.comptesImported} comptes, " + "${report.tauxImported} taux, " + "${report.operationsImported} opérations, " + "${report.perequationsImported} péréquations."
            }, onFailure = { "Erreur import : ${it.message}" })
        }
    }

    Card(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Synchronisation JSON (Android / SQLite)",
                style = MaterialTheme.typography.titleMedium
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = {
                        scope.launch {
                            runCatching {
                                val json = withContext(Dispatchers.IO) { exportJsonProvider() }
                                val stamp =
                                    SimpleDateFormat("yyyyMMdd-HHmmss", Locale.FRANCE).format(
                                        Date()
                                    )
                                pendingJsonToWrite = json
                                pendingExportSummary = buildJsonSummary(json)
                                exportLauncher.launch("budget-android-$stamp.json")
                            }.onFailure {
                                status = "Erreur préparation export : ${it.message}"
                            }
                        }
                    }, modifier = Modifier.weight(1f)
                ) {
                    Text("Exporter JSON")
                }

                OutlinedButton(
                    onClick = { importLauncher.launch(arrayOf("application/json", "text/*")) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Importer JSON")
                }
            }
            Text(
                text = status, style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

private fun buildJsonSummary(json: String): String? = runCatching {
    val root = JSONObject(json)
    val natures = root.optJSONArray("natures")?.length() ?: 0
    val comptes = root.optJSONArray("comptes")?.length() ?: 0
    val taux = root.optJSONArray("taux")?.length() ?: 0
    val operations = root.optJSONArray("operations")?.length() ?: 0
    val perequations = root.optJSONArray("perequations")?.length() ?: 0
    "$natures natures, $comptes comptes, $taux taux, $operations opérations, $perequations péréquations"
}.getOrNull()