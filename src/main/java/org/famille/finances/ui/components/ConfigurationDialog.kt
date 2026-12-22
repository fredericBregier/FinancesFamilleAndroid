package org.famille.finances.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import org.famille.finances.configuration.ConfigurationFinancesService

@Composable
fun ConfigurationDialog(
    initialEditionActif: Boolean,
    initialMaxBackups: Int,
    onSave: (editionActif: Boolean, maxBackups: Int) -> Unit,
    onDismiss: () -> Unit
) {
    var editionActif by remember(initialEditionActif) { mutableStateOf(initialEditionActif) }
    var maxBackupsText by remember(initialMaxBackups) { mutableStateOf(initialMaxBackups.toString()) }
    var erreurMaxBackups by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Configuration") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Édition Comptes & Natures", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Désactivée par défaut",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Switch(
                        checked = editionActif,
                        onCheckedChange = { editionActif = it }
                    )
                }

                OutlinedTextField(
                    value = maxBackupsText,
                    onValueChange = { raw ->
                        maxBackupsText = raw.filter { it.isDigit() }
                        erreurMaxBackups = false
                    },
                    label = {
                        Text(
                            "Backups auto conservés (${ConfigurationFinancesService.MIN_SAUVEGARDES_AUTO}–${ConfigurationFinancesService.MAX_SAUVEGARDES_AUTO})"
                        )
                    },
                    isError = erreurMaxBackups,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val parsed = maxBackupsText.toIntOrNull()
                    if (parsed == null || parsed < ConfigurationFinancesService.MIN_SAUVEGARDES_AUTO) {
                        erreurMaxBackups = true
                        return@TextButton
                    }
                    val clamped = parsed.coerceIn(
                        ConfigurationFinancesService.MIN_SAUVEGARDES_AUTO,
                        ConfigurationFinancesService.MAX_SAUVEGARDES_AUTO
                    )
                    onSave(editionActif, clamped)
                }
            ) {
                Text("Enregistrer")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annuler")
            }
        }
    )
}