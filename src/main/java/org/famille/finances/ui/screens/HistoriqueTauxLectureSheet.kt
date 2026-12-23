package org.famille.finances.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.famille.finances.metier.dto.TauxInteret
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoriqueTauxLectureSheet(
    nomCompte: String,
    taux: List<TauxInteret>,
    onDismiss: () -> Unit,
    editionActif: Boolean = false,
    erreurAction: String? = null,
    onCreerTaux: (LocalDate, BigDecimal) -> Unit = { _, _ -> },
    onModifierTaux: (Long, LocalDate, BigDecimal) -> Unit = { _, _, _ -> },
    onSupprimerTaux: (Long) -> Unit = {}
) {
    val formatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")
    var tauxEnEdition by remember { mutableStateOf<TauxInteret?>(null) }
    var afficherCreation by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Taux d’intérêts — $nomCompte",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                if (editionActif) {
                    Button(onClick = { afficherCreation = true }) {
                        Icon(Icons.Outlined.Add, contentDescription = null)
                        Text("Ajouter")
                    }
                }
            }

            if (!erreurAction.isNullOrBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = erreurAction,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Spacer(Modifier.height(8.dp))

            if (taux.isEmpty()) {
                Text(
                    text = "Aucun taux enregistré.",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(bottom = 24.dp)
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(bottom = 24.dp)
                ) {
                    items(taux.sortedByDescending { it.dateTaux() }, key = { it.id() }) { item ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.dateTaux().format(formatter))
                                Text(
                                    text = "${item.taux()} %",
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            if (editionActif) {
                                IconButton(onClick = { tauxEnEdition = item }) {
                                    Icon(
                                        imageVector = Icons.Outlined.Edit,
                                        contentDescription = "Modifier le taux"
                                    )
                                }
                                IconButton(onClick = { onSupprimerTaux(item.id()) }) {
                                    Icon(
                                        imageVector = Icons.Outlined.Delete,
                                        contentDescription = "Supprimer le taux",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (afficherCreation || tauxEnEdition != null) {
        val initial = tauxEnEdition
        TauxFormDialog(
            initial = initial,
            onDismiss = {
                afficherCreation = false
                tauxEnEdition = null
            },
            onConfirm = { date, valeur ->
                if (initial == null) {
                    onCreerTaux(date, valeur)
                } else {
                    onModifierTaux(initial.id(), date, valeur)
                }
                afficherCreation = false
                tauxEnEdition = null
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TauxFormDialog(
    initial: TauxInteret?,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate, BigDecimal) -> Unit
) {
    var dateEffet by remember(initial) {
        mutableStateOf(initial?.dateTaux() ?: LocalDate.now())
    }
    var afficherDatePicker by remember { mutableStateOf(false) }
    var tauxText by remember(initial) {
        mutableStateOf(initial?.taux()?.toPlainString() ?: "0")
    }
    var erreurLocale by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Nouveau taux" else "Modifier le taux") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { afficherDatePicker = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Date d’effet : ${dateEffet.format(DateTimeFormatter.ISO_LOCAL_DATE)}")
                }
                OutlinedTextField(
                    value = tauxText,
                    onValueChange = {
                        tauxText = it
                        erreurLocale = null
                    },
                    label = { Text("Taux annuel (%)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (erreurLocale != null) {
                    Text(
                        text = erreurLocale!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val valeur = tauxText.trim().replace(',', '.').toBigDecimalOrNull()
                if (valeur == null) {
                    erreurLocale = "Valeur de taux invalide"
                    return@TextButton
                }
                onConfirm(dateEffet, valeur)
            }) {
                Text("Enregistrer")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler") }
        }
    )

    if (afficherDatePicker) {
        val initialMillis = dateEffet.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { afficherDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    val millis = pickerState.selectedDateMillis
                    if (millis != null) {
                        dateEffet =
                            Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                    }
                    afficherDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { afficherDatePicker = false }) { Text("Annuler") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}
