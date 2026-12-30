package org.famille.finances.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.unit.dp
import org.famille.finances.configuration.ConfigurationFinancesService
import org.famille.finances.metier.dto.Compte
import org.famille.finances.metier.dto.Nature
import org.famille.finances.metier.dto.OperationAffichage
import org.famille.finances.metier.dto.Perequation
import org.famille.finances.metier.dto.TypeFrequence
import org.famille.finances.metier.dto.TypeTransaction
import org.famille.finances.metier.dto.VirementAffichage
import org.famille.finances.metier.outils.GestionDates
import org.famille.finances.ui.model.FeuilleCompte
import org.famille.finances.ui.model.SaisieAjustementDraft
import org.famille.finances.ui.model.SaisieOperationDraft
import org.famille.finances.ui.model.SaisieVirementDraft
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale
import java.util.UUID


private val IDS_NATURES_TECHNIQUES = setOf(
    ConfigurationFinancesService.ID_SOLDE_OPERATION,
    ConfigurationFinancesService.ID_PEREQUATION_OPERATION,
    ConfigurationFinancesService.ID_INTERETS_OPERATION,
    ConfigurationFinancesService.ID_VIREMENT_OPERATION
)

private fun filtrerNaturesPourSaisie(natures: List<Nature>): List<Nature> {
    val vues = mutableSetOf<String>()
    return natures.filter { it.id() !in IDS_NATURES_TECHNIQUES }.filter { n ->
        val cle = (n.libelle() ?: "").trim().lowercase(Locale.FRENCH)
        cle.isNotEmpty() && vues.add(cle)
    }
}

@Composable
private fun ChampDateLigne(
    label: String, date: LocalDate, onDateChange: (LocalDate) -> Unit,
    modifier: Modifier = Modifier, enabled: Boolean = true
) {
    var afficherPicker by remember { mutableStateOf(false) }

    OutlinedButton(
        onClick = { afficherPicker = true }, enabled = enabled, modifier = modifier.fillMaxWidth()
    ) {
        Text("$label : ${date.let { GestionDates.formaterDate(it) }}")
    }

    if (afficherPicker && enabled) {
        val initialMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)

        DatePickerDialog(onDismissRequest = { afficherPicker = false }, confirmButton = {
            TextButton(
                onClick = {
                    val millis = pickerState.selectedDateMillis
                    if (millis != null) {
                        val choisie =
                            Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                        onDateChange(choisie)
                    }
                    afficherPicker = false
                }) {
                Text("OK")
            }
        }, dismissButton = {
            TextButton(onClick = { afficherPicker = false }) {
                Text("Annuler")
            }
        }) {
            DatePicker(state = pickerState)
        }
    }
}

@Composable
private fun ChampDateOptionnelLigne(
    label: String,
    date: LocalDate?,
    dateInitialePicker: LocalDate,
    onDateChange: (LocalDate?) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    var afficherPicker by remember { mutableStateOf(false) }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedButton(
            onClick = { afficherPicker = true },
            enabled = enabled,
            modifier = Modifier.weight(1f)
        ) {
            val texteDate = date?.let { GestionDates.formaterDate(it) } ?: "Aucune"
            Text("$label : $texteDate")
        }
        if (date != null) {
            OutlinedButton(
                onClick = { onDateChange(null) },
                enabled = enabled
            ) {
                Text("Effacer")
            }
        }
    }

    if (afficherPicker && enabled) {
        val baseMillis = (date ?: dateInitialePicker)
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = baseMillis)

        DatePickerDialog(
            onDismissRequest = { afficherPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val millis = pickerState.selectedDateMillis
                        if (millis != null) {
                            val choisie = Instant.ofEpochMilli(millis)
                                .atZone(ZoneOffset.UTC)
                                .toLocalDate()
                            onDateChange(choisie)
                        }
                        afficherPicker = false
                    }
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { afficherPicker = false }) {
                    Text("Annuler")
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeuilleCompteHost(
    feuille: FeuilleCompte, compteCourantId: Long, dateDefaut: LocalDate, comptes: List<Compte>,
    natures: List<Nature>, erreurAction: String?, onDismiss: () -> Unit,
    onSaveOperation: (OperationAffichage) -> Unit, onDeleteOperation: (OperationAffichage) -> Unit,
    onSaveAjustement: (Perequation) -> Unit, onDeleteAjustement: (Perequation) -> Unit = { p ->
        onDeleteOperation(
            p.transformePerequation()
        )
    }, onSaveVirement: (VirementAffichage) -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (erreurAction != null) {
                Text(
                    text = erreurAction, color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            when (feuille) {
                is FeuilleCompte.OperationForm -> OperationSheetContent(
                    initial = feuille.initial, compteCourantId = compteCourantId,
                    dateDefaut = dateDefaut, natures = natures, onCancel = onDismiss,
                    onSave = onSaveOperation,
                    onDelete = feuille.initial?.let { op -> { onDeleteOperation(op) } })

                is FeuilleCompte.AjustementForm -> {
                    val pInitial = feuille.initial
                    val peutSupprimer =
                        pInitial != null && pInitial.id() != 0L && !pInitial.isAutomatique && pInitial.type() != TypeTransaction.INTERET
                    AjustementSheetContent(
                        initial = pInitial, compteCourantId = compteCourantId,
                        dateDefaut = dateDefaut, onCancel = onDismiss, onSave = onSaveAjustement,
                        onDelete = if (peutSupprimer) {
                            { onDeleteAjustement(pInitial) }
                        } else {
                            null
                        })
                }

                is FeuilleCompte.VirementForm -> VirementSheetContent(
                    initial = feuille.initial, compteSourceId = compteCourantId,
                    dateDefaut = dateDefaut, comptes = comptes, natures = natures,
                    onCancel = onDismiss,
                    onSave = onSaveVirement, onDelete = feuille.initial?.operationAffichage()
                        ?.let { op -> { onDeleteOperation(op) } })
            }
        }
    }
}

@Composable
private fun OperationSheetContent(
    initial: OperationAffichage?, compteCourantId: Long, dateDefaut: LocalDate,
    natures: List<Nature>, onCancel: () -> Unit, onSave: (OperationAffichage) -> Unit,
    onDelete: (() -> Unit)?
) {
    val naturesFiltrees = remember(natures) { filtrerNaturesPourSaisie(natures) }

    var draft by remember(initial, naturesFiltrees) {
        val natureDefaut = initial?.idNature()?.takeIf { it !in IDS_NATURES_TECHNIQUES && it > 0L }
            ?: (naturesFiltrees.firstOrNull()?.id() ?: 0L)
        val dateInitiale = initial?.date() ?: dateDefaut
        mutableStateOf(
            SaisieOperationDraft(
                id = initial?.id() ?: 0L,
                idCompte = initial?.idCompte() ?: compteCourantId,
                idNature = natureDefaut,
                label = initial?.label() ?: "",
                montantTexte = initial?.montant()?.toPlainString() ?: "",
                typeTransaction = initial?.typeTransaction() ?: TypeTransaction.DEPENSE,
                typeFrequence = initial?.typeFrequence() ?: TypeFrequence.UNIQUE,
                frequenceTexte = (initial?.frequence()?.takeIf { it > 0 } ?: 1).toString(),
                date = dateInitiale,
                dateDebut = initial?.debut() ?: dateInitiale,
                dateFin = initial?.fin()
            )
        )
    }
    var natureMenuExpanded by remember { mutableStateOf(false) }
    var freqMenuExpanded by remember { mutableStateOf(false) }

    val estAjustementOuInteret =
        draft.typeTransaction == TypeTransaction.PEREQUATION || draft.typeTransaction == TypeTransaction.INTERET

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = when {
                initial == null -> "Nouvelle opération"
                draft.typeTransaction == TypeTransaction.PEREQUATION -> "Modifier la péréquation"
                draft.typeTransaction == TypeTransaction.INTERET -> "Modifier les intérêts"
                else -> "Modifier l'opération"
            },
            style = MaterialTheme.typography.titleMedium
        )
    }

    if (draft.typeFrequence == TypeFrequence.UNIQUE) {
        ChampDateLigne(
            label = "Date",
            date = draft.date,
            onDateChange = { nouvelleDate ->
                draft = draft.copy(date = nouvelleDate, dateDebut = nouvelleDate)
            }
        )
    } else {
        ChampDateLigne(
            label = "Date de début",
            date = draft.dateDebut,
            onDateChange = { nouvelleDate ->
                draft = draft.copy(dateDebut = nouvelleDate)
            }
        )
        ChampDateOptionnelLigne(
            label = "Date de fin",
            date = draft.dateFin,
            dateInitialePicker = draft.dateDebut,
            onDateChange = { nouvelleFin ->
                draft = draft.copy(dateFin = nouvelleFin)
            }
        )
    }

    OutlinedTextField(
        value = draft.label, onValueChange = { draft = draft.copy(label = it) },
        label = { Text("Libellé") }, modifier = Modifier.fillMaxWidth()
    )

    OutlinedTextField(
        value = draft.montantTexte,
        onValueChange = { draft = draft.copy(montantTexte = it) }, label = {
            Text(
                if (draft.typeTransaction == TypeTransaction.PEREQUATION) {
                    "Solde réel constaté (€)"
                } else {
                    "Montant (€)"
                }
            )
        }, modifier = Modifier.fillMaxWidth()
    )

    if (!estAjustementOuInteret) {
        Box(modifier = Modifier.fillMaxWidth()) {
            val natureLabel = naturesFiltrees.firstOrNull { it.id() == draft.idNature }?.libelle()
                ?: natures.firstOrNull { it.id() == draft.idNature }?.libelle()
                ?: "Choisir une nature"
            OutlinedButton(
                onClick = { natureMenuExpanded = true }, modifier = Modifier.fillMaxWidth()
            ) {
                Text("Nature : $natureLabel")
            }
            DropdownMenu(
                expanded = natureMenuExpanded, onDismissRequest = { natureMenuExpanded = false }) {
                naturesFiltrees.forEach { n ->
                    DropdownMenuItem(text = { Text(n.libelle()) }, onClick = {
                        draft = draft.copy(idNature = n.id())
                        natureMenuExpanded = false
                    })
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()
        ) {
            listOf(TypeTransaction.DEPENSE, TypeTransaction.RECETTE).forEach { type ->
                OutlinedButton(
                    onClick = { draft = draft.copy(typeTransaction = type) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (draft.typeTransaction == type) "✓ ${type.name}" else type.name)
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()
        ) {
            Box(modifier = Modifier.weight(1.3f)) {
                OutlinedButton(
                    onClick = { freqMenuExpanded = true }, modifier = Modifier.fillMaxWidth()
                ) {
                    Text(draft.typeFrequence.name, maxLines = 1, softWrap = false)
                }
                DropdownMenu(
                    expanded = freqMenuExpanded, onDismissRequest = { freqMenuExpanded = false }) {
                    TypeFrequence.entries.forEach { freqType ->
                        DropdownMenuItem(text = { Text(freqType.name) }, onClick = {
                            val nextDebut =
                                if (freqType != TypeFrequence.UNIQUE && draft.dateDebut == draft.date) {
                                    initial?.debut() ?: draft.date
                                } else {
                                    draft.dateDebut
                                }
                            draft = draft.copy(typeFrequence = freqType, dateDebut = nextDebut)
                            freqMenuExpanded = false
                        })
                    }
                }
            }
            if (draft.typeFrequence != TypeFrequence.UNIQUE) {
                OutlinedTextField(
                    value = draft.frequenceTexte,
                    onValueChange = { draft = draft.copy(frequenceTexte = it) },
                    label = { Text("Intervalle") }, modifier = Modifier.weight(0.5f)
                )
            }
        }
    }

    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp, bottom = 8.dp)
    ) {
        if (onDelete != null) {
            OutlinedButton(onClick = onDelete) { Text("Supprimer") }
        }
        OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) { Text("Annuler") }
        Button(
            onClick = {
                val montant =
                    draft.montantTexte.replace(',', '.').toBigDecimalOrNull() ?: BigDecimal.ZERO
                val freq = if (draft.typeFrequence == TypeFrequence.UNIQUE) {
                    1
                } else {
                    draft.frequenceTexte.toIntOrNull()?.coerceAtLeast(1) ?: 1
                }
                val debut = if (draft.typeFrequence == TypeFrequence.UNIQUE) {
                    draft.date
                } else {
                    draft.dateDebut
                }
                val fin = if (draft.typeFrequence == TypeFrequence.UNIQUE) {
                    null
                } else {
                    draft.dateFin?.let { f -> if (f.isBefore(debut)) debut else f }
                }
                val dateAffichage = if (draft.typeFrequence == TypeFrequence.UNIQUE) {
                    debut
                } else {
                    draft.date
                }
                onSave(
                    OperationAffichage(
                        draft.id, draft.idCompte, draft.idNature, draft.label.trim(), montant,
                        draft.typeTransaction, draft.typeFrequence, dateAffichage, freq, debut,
                        fin, initial?.virement()
                    )
                )
            }, modifier = Modifier.weight(1f)
        ) { Text("Enregistrer") }
    }
}

@Composable
private fun AjustementSheetContent(
    initial: Perequation?, compteCourantId: Long, dateDefaut: LocalDate, onCancel: () -> Unit,
    onSave: (Perequation) -> Unit, onDelete: (() -> Unit)?
) {
    val estLectureSeule =
        initial?.isAutomatique == true || initial?.type() == TypeTransaction.INTERET

    var draft by remember(initial) {
        mutableStateOf(
            SaisieAjustementDraft(
                id = initial?.id() ?: 0L, idCompte = initial?.idCompte() ?: compteCourantId,
                libelle = initial?.libelle() ?: "Péréquation",
                montantReelTexte = initial?.montantReel()?.toPlainString() ?: "",
                date = initial?.date() ?: dateDefaut, automatique = initial?.isAutomatique ?: false
            )
        )
    }

    Text(
        text = when {
            initial?.type() == TypeTransaction.INTERET -> "Intérêts automatiques"
            estLectureSeule -> "Péréquation automatique"
            initial == null || initial.id() == 0L -> "Ajustement / Péréquation"
            else -> "Modifier la péréquation"
        }, style = MaterialTheme.typography.titleMedium
    )

    if (estLectureSeule) {
        Text(
            text = "Calcul automatique : non modifiable et non supprimable manuellement.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall
        )
    }

    ChampDateLigne(
        label = "Date", date = draft.date, onDateChange = { draft = draft.copy(date = it) },
        enabled = !estLectureSeule
    )

    OutlinedTextField(
        value = draft.libelle, onValueChange = { draft = draft.copy(libelle = it) },
        label = { Text("Libellé") }, enabled = !estLectureSeule, readOnly = estLectureSeule,
        modifier = Modifier.fillMaxWidth()
    )

    OutlinedTextField(
        value = draft.montantReelTexte,
        onValueChange = { draft = draft.copy(montantReelTexte = it) }, label = {
            Text(
                if (initial?.type() == TypeTransaction.INTERET) {
                    "Montant calculé (€)"
                } else {
                    "Solde réel constaté (€)"
                }
            )
        }, enabled = !estLectureSeule, readOnly = estLectureSeule,
        modifier = Modifier.fillMaxWidth()
    )

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        if (onDelete != null && !estLectureSeule) {
            OutlinedButton(onClick = onDelete) { Text("Supprimer") }
        }
        OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) {
            Text(if (estLectureSeule) "Fermer" else "Annuler")
        }
        if (!estLectureSeule) {
            Button(
                onClick = {
                    val montant = draft.montantReelTexte.replace(',', '.').toBigDecimalOrNull()
                        ?: BigDecimal.ZERO
                    onSave(
                        Perequation(
                            draft.id, draft.idCompte, draft.date, montant,
                            draft.libelle.trim().ifEmpty { "Péréquation" },
                            TypeTransaction.PEREQUATION, false
                        )
                    )
                }, modifier = Modifier.weight(1f)
            ) { Text("Enregistrer") }
        }
    }
}

@Composable
private fun VirementSheetContent(
    initial: VirementAffichage?, compteSourceId: Long, dateDefaut: LocalDate, comptes: List<Compte>,
    natures: List<Nature>, onCancel: () -> Unit, onSave: (VirementAffichage) -> Unit,
    onDelete: (() -> Unit)?
) {
    val baseOp = initial?.operationAffichage()
    val sourceInitiale = baseOp?.idCompte() ?: compteSourceId
    val cibleInitiale =
        initial?.idCompteCible() ?: (comptes.firstOrNull { it.id() != sourceInitiale }?.id() ?: 0L)

    var draft by remember(initial, sourceInitiale, cibleInitiale) {
        mutableStateOf(
            SaisieVirementDraft(
                idCompteSource = sourceInitiale, idCompteCible = cibleInitiale,
                idNature = initial?.operationAffichage()?.idNature()?.takeIf { it > 0L }
                    ?: ConfigurationFinancesService.ID_VIREMENT_OPERATION,
                label = baseOp?.label() ?: "Virement",
                montantTexte = baseOp?.montant()?.toPlainString() ?: "",
                date = baseOp?.date() ?: dateDefaut,
                typeFrequence = baseOp?.typeFrequence() ?: TypeFrequence.UNIQUE,
                frequenceTexte = (baseOp?.frequence()?.takeIf { it > 0 } ?: 1).toString(),
                dateFin = baseOp?.fin()
            )
        )
    }
    var sourceMenuExpanded by remember { mutableStateOf(false) }
    var cibleMenuExpanded by remember { mutableStateOf(false) }

    val comptesSources = remember(comptes, draft.idCompteCible) {
        comptes.filter { it.id() != draft.idCompteCible }
    }
    val comptesCibles = remember(comptes, draft.idCompteSource) {
        comptes.filter { it.id() != draft.idCompteSource }
    }

    Text(
        text = if (initial == null) "Nouveau virement" else "Modifier le virement",
        style = MaterialTheme.typography.titleMedium
    )

    Box(modifier = Modifier.fillMaxWidth()) {
        val sourceNom = comptes.firstOrNull { it.id() == draft.idCompteSource }?.nom()
            ?: "Compte #${draft.idCompteSource}"
        OutlinedButton(
            onClick = { sourceMenuExpanded = true }, modifier = Modifier.fillMaxWidth()
        ) {
            Text("Compte source (débit) : $sourceNom")
        }
        DropdownMenu(
            expanded = sourceMenuExpanded, onDismissRequest = { sourceMenuExpanded = false }) {
            comptesSources.forEach { c ->
                DropdownMenuItem(text = { Text(c.nom()) }, onClick = {
                    draft = draft.copy(idCompteSource = c.id())
                    sourceMenuExpanded = false
                })
            }
        }
    }

    Box(modifier = Modifier.fillMaxWidth()) {
        val cibleNom = comptes.firstOrNull { it.id() == draft.idCompteCible }?.nom()
            ?: "Compte #${draft.idCompteCible}"
        OutlinedButton(
            onClick = { cibleMenuExpanded = true }, modifier = Modifier.fillMaxWidth()
        ) {
            Text("Compte cible (crédit) : $cibleNom")
        }
        DropdownMenu(
            expanded = cibleMenuExpanded, onDismissRequest = { cibleMenuExpanded = false }) {
            comptesCibles.forEach { c ->
                DropdownMenuItem(text = { Text(c.nom()) }, onClick = {
                    draft = draft.copy(idCompteCible = c.id())
                    cibleMenuExpanded = false
                })
            }
        }
    }

    if (draft.idCompteSource == draft.idCompteCible || draft.idCompteSource == 0L || draft.idCompteCible == 0L) {
        Text(
            text = "Choisissez deux comptes distincts.", color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodySmall
        )
    }

    var typeTransactionVirement by remember(initial) {
        mutableStateOf(baseOp?.typeTransaction()?.takeIf {
            it == TypeTransaction.DEPENSE || it == TypeTransaction.RECETTE
        } ?: TypeTransaction.DEPENSE)
    }
    var freqMenuExpanded by remember { mutableStateOf(false) }

    // Date de début
    ChampDateLigne(
        label = "Date de début",
        date = draft.date,
        onDateChange = { draft = draft.copy(date = it) }
    )

    // Date de fin (optionnel) + Effacer sur la même ligne
    if (draft.typeFrequence != TypeFrequence.UNIQUE) {
        ChampDateOptionnelLigne(
            label = "Date de fin",
            date = draft.dateFin,
            dateInitialePicker = draft.date,
            onDateChange = { nouvelleFin ->
                draft = draft.copy(dateFin = nouvelleFin)
            }
        )
    }

    // Libellé
    OutlinedTextField(
        value = draft.label,
        onValueChange = { draft = draft.copy(label = it) },
        label = { Text("Libellé") },
        modifier = Modifier.fillMaxWidth()
    )

    // Montant
    OutlinedTextField(
        value = draft.montantTexte,
        onValueChange = { draft = draft.copy(montantTexte = it) },
        label = { Text("Montant (€)") },
        modifier = Modifier.fillMaxWidth()
    )

    // Nature (par défaut VIREMENT)
    val naturesVirement = remember(natures) {
        val virementNature =
            natures.firstOrNull { it.id() == ConfigurationFinancesService.ID_VIREMENT_OPERATION }
        val autres = filtrerNaturesPourSaisie(natures)
        listOfNotNull(virementNature) +
                autres.filter { it.id() != ConfigurationFinancesService.ID_VIREMENT_OPERATION }
    }
    var natureMenuExpanded by remember { mutableStateOf(false) }
    val natureLabel = naturesVirement.firstOrNull { it.id() == draft.idNature }?.libelle()
        ?: natures.firstOrNull { it.id() == draft.idNature }?.libelle()
        ?: "VIREMENT"
    Box(modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(
            onClick = { natureMenuExpanded = true },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Nature : $natureLabel")
        }
        DropdownMenu(
            expanded = natureMenuExpanded,
            onDismissRequest = { natureMenuExpanded = false }
        ) {
            naturesVirement.forEach { n ->
                DropdownMenuItem(
                    text = { Text(n.libelle()) },
                    onClick = {
                        draft = draft.copy(idNature = n.id())
                        natureMenuExpanded = false
                    }
                )
            }
        }
    }

    // Dépense ou Recette
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        listOf(TypeTransaction.DEPENSE, TypeTransaction.RECETTE).forEach { type ->
            OutlinedButton(
                onClick = { typeTransactionVirement = type },
                modifier = Modifier.weight(1f)
            ) {
                Text(if (typeTransactionVirement == type) "✓ ${type.name}" else type.name)
            }
        }
    }

    // Fréquence et Intervalle sur la même ligne
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(modifier = Modifier.weight(1.3f)) {
            OutlinedButton(
                onClick = { freqMenuExpanded = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(draft.typeFrequence.name, maxLines = 1, softWrap = false)
            }
            DropdownMenu(
                expanded = freqMenuExpanded,
                onDismissRequest = { freqMenuExpanded = false }
            ) {
                TypeFrequence.entries.forEach { freq ->
                    DropdownMenuItem(
                        text = { Text(freq.name) },
                        onClick = {
                            draft = draft.copy(
                                typeFrequence = freq,
                                dateFin = if (freq == TypeFrequence.UNIQUE) null else draft.dateFin
                            )
                            freqMenuExpanded = false
                        }
                    )
                }
            }
        }
        if (draft.typeFrequence != TypeFrequence.UNIQUE) {
            OutlinedTextField(
                value = draft.frequenceTexte,
                onValueChange = { draft = draft.copy(frequenceTexte = it) },
                label = { Text("Intervalle") },
                modifier = Modifier.weight(0.7f)
            )
        }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        if (onDelete != null) {
            OutlinedButton(onClick = onDelete) { Text("Supprimer") }
        }
        OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) { Text("Annuler") }
        Button(
            onClick = {
                val montant = draft.toMontant() ?: return@Button
                val idNatureVirement = draft.idNature.takeIf { it > 0L }
                    ?: ConfigurationFinancesService.ID_VIREMENT_OPERATION
                val freqInterval = draft.frequenceTexte.toIntOrNull()?.takeIf { it > 0 } ?: 1
                val finEffective =
                    if (draft.typeFrequence == TypeFrequence.UNIQUE) null else draft.dateFin
                val op = OperationAffichage(
                    baseOp?.id() ?: 0L, draft.idCompteSource, idNatureVirement,
                    draft.label.trim().ifEmpty { "Virement" }, montant, typeTransactionVirement,
                    draft.typeFrequence, draft.date, freqInterval, draft.date, finEffective,
                    baseOp?.virement() ?: UUID.randomUUID()
                )
                onSave(VirementAffichage(op, draft.idCompteCible))
            },
            enabled = draft.idCompteSource != 0L && draft.idCompteCible != 0L && draft.idCompteCible != draft.idCompteSource && (draft.toMontant()
                ?: BigDecimal.ZERO) > BigDecimal.ZERO, modifier = Modifier.weight(1f)
        ) { Text("Enregistrer") }
    }
}