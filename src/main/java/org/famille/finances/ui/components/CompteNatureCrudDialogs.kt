package org.famille.finances.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.famille.finances.metier.dto.Compte
import org.famille.finances.metier.dto.Nature
import org.famille.finances.metier.dto.TypeCompte
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.TreeMap

@Composable
fun NatureFormDialog(
    initial: Nature?,
    erreur: String?,
    onDismiss: () -> Unit,
    onConfirm: (libelle: String) -> Unit,
    onDelete: (() -> Unit)? = null,
    lectureSeule: Boolean = false
) {
    var libelle by remember(initial) { mutableStateOf(initial?.libelle() ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Nouvelle nature" else "Modifier la nature") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = libelle,
                    onValueChange = { libelle = it },
                    enabled = !lectureSeule,
                    label = { Text("Libellé") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (!erreur.isNullOrBlank()) {
                    Text(
                        erreur,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !lectureSeule,
                onClick = { onConfirm(libelle.trim()) }
            ) {
                Text("Enregistrer")
            }
        },
        dismissButton = {
            if (initial != null && onDelete != null && !lectureSeule) {
                TextButton(onClick = onDelete) {
                    Text("Supprimer", color = MaterialTheme.colorScheme.error)
                }
            }
            TextButton(onClick = onDismiss) { Text("Annuler") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompteFormDialog(
    initial: Compte?,
    erreur: String?,
    onDismiss: () -> Unit,
    onConfirm: (compte: Compte) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    var nom by remember(initial) { mutableStateOf(initial?.nom() ?: "") }
    var soldeText by remember(initial) {
        mutableStateOf(initial?.balanceInitial()?.toPlainString() ?: "0")
    }
    var dateDebut by remember(initial) {
        mutableStateOf(initial?.dateDebut() ?: LocalDate.now())
    }
    var afficherDatePicker by remember { mutableStateOf(false) }
    var typeSelectionne by remember(initial) {
        mutableStateOf(initial?.type() ?: TypeCompte.COURANT)
    }
    var menuOuvert by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Nouveau compte" else "Modifier le compte") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = nom,
                    onValueChange = { nom = it },
                    label = { Text("Nom du compte") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                ExposedDropdownMenuBox(
                    expanded = menuOuvert,
                    onExpandedChange = { menuOuvert = it }
                ) {
                    OutlinedTextField(
                        value = typeSelectionne.name,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Type") },
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(
                                expanded = menuOuvert
                            )
                        },
                        modifier = Modifier
                            .menuAnchor(
                                ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled = true
                            )
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = menuOuvert,
                        onDismissRequest = { menuOuvert = false }
                    ) {
                        TypeCompte.entries.forEach { type ->
                            DropdownMenuItem(
                                text = { Text(type.name) },
                                onClick = {
                                    typeSelectionne = type
                                    menuOuvert = false
                                }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = soldeText,
                    onValueChange = { soldeText = it },
                    label = { Text("Solde initial") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = { afficherDatePicker = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "Date début : ${
                            dateDebut.format(
                                DateTimeFormatter.ofPattern("dd-MM-yyyy", Locale.FRANCE)
                            )
                        }"
                    )
                }
                if (!erreur.isNullOrBlank()) {
                    Text(
                        erreur, color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val solde = soldeText.replace(',', '.').toBigDecimalOrNull() ?: BigDecimal.ZERO
                    val compte = Compte(
                        initial?.id() ?: 0L,
                        nom.trim(),
                        solde,
                        dateDebut,
                        typeSelectionne,
                        initial?.tauxInterets() ?: TreeMap()
                    )
                    onConfirm(compte)
                }
            ) {
                Text("Enregistrer")
            }
        },
        dismissButton = {
            if (initial != null && onDelete != null) {
                TextButton(onClick = onDelete) {
                    Text("Supprimer", color = MaterialTheme.colorScheme.error)
                }
            }
            TextButton(onClick = onDismiss) { Text("Annuler") }
        }
    )

    if (afficherDatePicker) {
        val initialMillis = dateDebut.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { afficherDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    val millis = pickerState.selectedDateMillis
                    if (millis != null) {
                        dateDebut =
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
