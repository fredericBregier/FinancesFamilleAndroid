package org.famille.finances.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.famille.finances.metier.dto.Compte
import org.famille.finances.metier.dto.OperationAffichage
import org.famille.finances.metier.dto.TypeFrequence
import org.famille.finances.metier.dto.TypeTransaction
import org.famille.finances.metier.outils.GestionDates
import org.famille.finances.metier.outils.GestionEuros
import org.famille.finances.ui.DetailCompteUiState
import org.famille.finances.ui.model.CompteResumeUi
import org.famille.finances.ui.model.OperationLigneUi
import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale


private fun formaterFrequence(op: OperationAffichage): String? {
    if (op.typeTransaction() == TypeTransaction.PEREQUATION || op.typeTransaction() == TypeTransaction.INTERET) {
        return null
    }
    val freq = op.frequence().coerceAtLeast(1)
    return when (op.typeFrequence()) {
        TypeFrequence.UNIQUE -> "Unique"
        TypeFrequence.HEBDOMADAIRE -> if (freq == 1) "Hebdomadaire" else "Tous les $freq semaines"
        TypeFrequence.MENSUEL -> if (freq == 1) "Mensuelle" else "Tous les $freq mois"
        TypeFrequence.ANNUEL -> if (freq == 1) "Annuelle" else "Tous les $freq ans"
        null -> null
    }
}

private fun calculerLignesAvecSolde(state: DetailCompteUiState): List<OperationLigneUi> {
    val triees = state.operations.sortedWith(
        compareBy<OperationAffichage> { it.date() }.thenBy { if (it.typeTransaction() == TypeTransaction.PEREQUATION) 0 else 1 }
            .thenBy { it.typeTransaction()?.ordinal ?: Int.MAX_VALUE }.thenBy { it.id() })

    var soldeCourant =
        state.dernierePerequation?.montantReel() ?: state.compte.balanceInitial() ?: BigDecimal.ZERO

    return triees.map { op ->
        val montant = op.montant() ?: BigDecimal.ZERO
        soldeCourant = when (op.typeTransaction()) {
            TypeTransaction.PEREQUATION -> montant
            TypeTransaction.DEPENSE -> soldeCourant.subtract(montant)
            TypeTransaction.RECETTE, TypeTransaction.INTERET -> soldeCourant.add(montant)
            null -> soldeCourant
        }
        OperationLigneUi(operation = op, soldeApres = soldeCourant)
    }
}

@Composable
fun ComptesRootScreen(
    comptes: List<CompteResumeUi>, detailState: DetailCompteUiState?,
    onSelectCompte: (Long) -> Unit, onCloseDetail: () -> Unit, onChangeMois: (YearMonth) -> Unit,
    onOperationClick: (OperationAffichage) -> Unit, onNouvelleOperation: () -> Unit,
    onNouveauVirement: () -> Unit, onNouvellePerequation: () -> Unit,
    onToggleVueAnnuelle: () -> Unit = {}, modifier: Modifier = Modifier,
    onVoirTaux: (Compte) -> Unit = {}, editionActif: Boolean = false,
    onEditerCompte: (Compte) -> Unit = {}, recettesAnnuelles: BigDecimal? = null,
    depensesAnnuelles: BigDecimal? = null, anneeReference: Int = LocalDate.now().year,
    onChangeAnnee: (Int) -> Unit = {}
) {
    if (detailState == null) {
        ListeComptesScreen(
            comptes = comptes, onSelectCompte = onSelectCompte, onVoirTaux = onVoirTaux,
            modifier = modifier, editionActif = editionActif, onEditerCompte = onEditerCompte,
            recettesAnnuelles = recettesAnnuelles, depensesAnnuelles = depensesAnnuelles,
            anneeReference = anneeReference, onChangeAnnee = onChangeAnnee
        )
    } else {
        DetailCompteScreen(
            state = detailState, onBack = onCloseDetail, onChangeMois = onChangeMois,
            onOperationClick = onOperationClick, onNouvelleOperation = onNouvelleOperation,
            onNouveauVirement = onNouveauVirement, onNouvellePerequation = onNouvellePerequation,
            onToggleVueAnnuelle = onToggleVueAnnuelle, modifier = modifier
        )
    }
}

@Composable
private fun ListeComptesScreen(
    comptes: List<CompteResumeUi>, onSelectCompte: (Long) -> Unit, onVoirTaux: (Compte) -> Unit,
    modifier: Modifier = Modifier, editionActif: Boolean = false,
    onEditerCompte: (Compte) -> Unit = {}, recettesAnnuelles: BigDecimal? = null,
    depensesAnnuelles: BigDecimal? = null, anneeReference: Int = LocalDate.now().year,
    onChangeAnnee: (Int) -> Unit = {}
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Comptes", style = MaterialTheme.typography.titleLarge)
                IconButton(onClick = { onChangeAnnee(anneeReference - 1) }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Année précédente"
                    )
                }
                Text(
                    text = anneeReference.toString(), style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                IconButton(onClick = { onChangeAnnee(anneeReference + 1) }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = "Année suivante"
                    )
                }
            }
            if (recettesAnnuelles != null || depensesAnnuelles != null) {
                val rec = recettesAnnuelles ?: BigDecimal.ZERO
                val dep = depensesAnnuelles ?: BigDecimal.ZERO
                Text(
                    "$anneeReference : +${
                        GestionEuros.formaterMontant(
                            rec
                        )
                    } € / -${GestionEuros.formaterMontant(dep)} €",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(4.dp))

        if (comptes.isEmpty()) {
            Text(
                "Aucun compte en base.", style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            return
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            items(comptes, key = { it.compte.id() }) { item ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectCompte(item.compte.id()) }) {
                    Column(Modifier.padding(horizontal = 10.dp, vertical = 4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                item.compte.nom(), style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f)
                            )
                            if (editionActif) {
                                IconButton(
                                    onClick = { onEditerCompte(item.compte) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Edit,
                                        contentDescription = "Modifier le compte",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Text(
                                "${GestionEuros.formaterMontant(item.soldeActuel)} €",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(Modifier.height(0.dp))
                        Text(
                            "Type : ${item.compte.type().name} (Solde initial : ${
                                GestionEuros.formaterMontant(
                                    item.compte.balanceInitial()
                                )
                            } €)", style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val hasTaux = !item.compte.tauxInterets().isNullOrEmpty()
                        val delta = item.deltaAnnuel
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (delta != null) {
                                val deltaVal = delta.delta()
                                val signe = if (deltaVal > BigDecimal.ZERO) "+" else ""
                                val dateRefFmt = delta.dateDerniereCorrection()
                                    ?.let { GestionDates.formaterDate(it) } ?: ""
                                val suffixeDate =
                                    if (dateRefFmt.isNotBlank()) " ($dateRefFmt)" else ""
                                Text(
                                    "Delta annuel : $signe${
                                        GestionEuros.formaterMontant(
                                            deltaVal
                                        )
                                    } €$suffixeDate", style = MaterialTheme.typography.bodySmall,
                                    color = if (deltaVal >= BigDecimal.ZERO) Color(
                                        0xFF2E7D32
                                    ) else MaterialTheme.colorScheme.error,
                                    modifier = Modifier.weight(1f)
                                )
                            } else {
                                Spacer(Modifier.weight(1f))
                            }
                            if (hasTaux || editionActif) {
                                TextButton(
                                    onClick = { onVoirTaux(item.compte) },
                                    modifier = Modifier.heightIn(min = 24.dp),
                                    contentPadding = PaddingValues(
                                        horizontal = 6.dp, vertical = 0.dp
                                    )
                                ) {
                                    Text(
                                        if (hasTaux) "Taux" else "+ Taux",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                        }
                        val resumeCompte = remember(item.compte.id(), anneeReference) {
                            runCatching {
                                org.famille.finances.backend.FinancesContainer.getInstance()
                                    ?.calculDeltaAjustement()?.calculerResumeAnnuelCompte(
                                        item.compte.id(), LocalDate.of(anneeReference, 12, 31)
                                    )
                            }.getOrNull()
                        }
                        if (resumeCompte != null) {
                            val recCompte = resumeCompte.recettes() ?: BigDecimal.ZERO
                            val depCompte = resumeCompte.depenses() ?: BigDecimal.ZERO
                            Text(
                                "Recettes $anneeReference : +${
                                    GestionEuros.formaterMontant(
                                        recCompte
                                    )
                                } €  ·  Dépenses : -${GestionEuros.formaterMontant(depCompte)} €",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}


@Composable
private fun DetailCompteScreen(
    state: DetailCompteUiState, onBack: () -> Unit, onChangeMois: (YearMonth) -> Unit,
    onOperationClick: (OperationAffichage) -> Unit, onNouvelleOperation: () -> Unit,
    onNouveauVirement: () -> Unit, onNouvellePerequation: () -> Unit,
    onToggleVueAnnuelle: () -> Unit = {}, modifier: Modifier = Modifier
) {
    var afficherCalculatrice by remember { mutableStateOf(false) }
    val lignes = remember(state.operations, state.dernierePerequation, state.compte) {
        calculerLignesAvecSolde(state)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Retour aux comptes"
                    )
                }
                Column {
                    Text(
                        state.compte.nom(), style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    state.dernierePerequation?.let { p ->
                        Text(
                            "Péréqu. : ${p.montantReel()} € (${
                            p.date().let { GestionDates.formaterDate(it) }
                        })", style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onToggleVueAnnuelle) {
                    Text(if (state.vueAnnuelle) "Mensuel" else "Annuel")
                }
                TextButton(onClick = { afficherCalculatrice = !afficherCalculatrice }) {
                    Text(if (afficherCalculatrice) "Masquer solde" else "Solde")
                }
            }
        }

        // Sélecteur de mois compact avec saut rapide Mois/Année
        var afficherSelecteurMois by remember { mutableStateOf(false) }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 0.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    onChangeMois(
                        if (state.vueAnnuelle) state.moisCourant.minusYears(1)
                        else state.moisCourant.minusMonths(1)
                    )
                }, modifier = Modifier.height(36.dp)
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = if (state.vueAnnuelle) "Année précédente" else "Mois précédent"
                )
            }
            Text(
                if (state.vueAnnuelle) {
                "Année ${state.moisCourant.year}"
            } else {
                state.moisCourant.let { GestionDates.formaterMoisAnnee(it) }
                    .replaceFirstChar { it.titlecase(Locale.FRENCH) }
            }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .clickable { afficherSelecteurMois = true }
                    .padding(horizontal = 12.dp, vertical = 6.dp))
            IconButton(
                onClick = {
                    onChangeMois(
                        if (state.vueAnnuelle) state.moisCourant.plusYears(1)
                        else state.moisCourant.plusMonths(1)
                    )
                }, modifier = Modifier.height(36.dp)
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = if (state.vueAnnuelle) "Année suivante" else "Mois suivant"
                )
            }
        }
        if (afficherSelecteurMois) {
            SelecteurMoisAnneeDialog(
                moisCourant = state.moisCourant, onDismiss = { afficherSelecteurMois = false },
                onConfirm = { cible ->
                    afficherSelecteurMois = false
                    onChangeMois(cible)
                })
        }

        Row(
            modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedButton(onClick = onNouvelleOperation, modifier = Modifier.weight(1f)) {
                Text("Opération", style = MaterialTheme.typography.labelMedium)
            }
            OutlinedButton(onClick = onNouveauVirement, modifier = Modifier.weight(1f)) {
                Text("Virement", style = MaterialTheme.typography.labelMedium)
            }
            OutlinedButton(onClick = onNouvellePerequation, modifier = Modifier.weight(1f)) {
                Text("Ajuster", style = MaterialTheme.typography.labelMedium)
            }
        }

        if (afficherCalculatrice) {
            val soldeFinMois =
                lignes.lastOrNull()?.soldeApres ?: state.dernierePerequation?.montantReel()
                ?: state.compte.balanceInitial() ?: BigDecimal.ZERO
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
            ) {
                Text(
                    "${if (state.vueAnnuelle) "Solde calculé en fin d'année" else "Solde calculé en fin de mois"} : ${
                        GestionEuros.formaterMontant(
                            soldeFinMois
                        )
                    } €", modifier = Modifier.padding(12.dp), fontWeight = FontWeight.SemiBold
                )
            }
        }


        HorizontalDivider(Modifier.padding(vertical = 4.dp))

        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            itemsIndexed(
                items = lignes, key = { index, ligne ->
                    val op = ligne.operation
                    "${index}_${op.id()}_${op.date()}_${op.typeTransaction()?.name}"
                }) { _, ligne ->
                val op = ligne.operation
                val freqLabel = formaterFrequence(op)
                val virementTag = if (op.virement() != null) " • Virement" else ""
                val nomNature = state.nomsNaturesParId[op.idNature()]
                val meta = buildString {
                    append(
                        "${
                        op.date().let { GestionDates.formaterDate(it) }
                    } • ${op.typeTransaction().name}")
                    if (!nomNature.isNullOrBlank()) {
                        append(" • $nomNature")
                    }
                    append(virementTag)
                    if (freqLabel != null) {
                        append(" • $freqLabel")
                    }
                }
                Row(modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOperationClick(op) }
                    .padding(vertical = 5.dp), horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(op.label() ?: "", fontWeight = FontWeight.Medium)
                        Text(
                            meta, style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        val couleurMontant = when (op.typeTransaction()) {
                            TypeTransaction.DEPENSE -> MaterialTheme.colorScheme.error
                            TypeTransaction.RECETTE, TypeTransaction.INTERET -> Color(0xFF2E7D32)
                            TypeTransaction.PEREQUATION -> Color(0xFF1565C0)
                            null -> MaterialTheme.colorScheme.onSurface
                        }
                        Text(
                            "${GestionEuros.formaterMontant(op.montant())} €",
                            fontWeight = FontWeight.SemiBold, color = couleurMontant
                        )
                        val soldeNegatif = ligne.soldeApres.compareTo(BigDecimal.ZERO) < 0
                        Box(
                            modifier = if (soldeNegatif) {
                                Modifier
                                    .background(
                                        color = MaterialTheme.colorScheme.errorContainer,
                                        shape = RoundedCornerShape(4.dp)
                                    )
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            } else {
                                Modifier
                            }
                        ) {
                            Text(
                                "Solde : ${GestionEuros.formaterMontant(ligne.soldeApres)} €",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = if (soldeNegatif) FontWeight.Bold else FontWeight.Normal,
                                color = if (soldeNegatif) {
                                    MaterialTheme.colorScheme.onErrorContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                }
                HorizontalDivider()
            }
        }
    }
}

@Composable
internal fun SelecteurMoisAnneeDialog(
    moisCourant: YearMonth, onDismiss: () -> Unit, onConfirm: (YearMonth) -> Unit
) {
    var annee by remember(moisCourant) { mutableIntStateOf(moisCourant.year) }
    var mois by remember(moisCourant) { mutableIntStateOf(moisCourant.monthValue) }
    val nomsMois = listOf(
        "Jan", "Fév", "Mar", "Avr", "Mai", "Juin", "Juil", "Août", "Sep", "Oct", "Nov", "Déc"
    )
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Aller à un mois") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = { annee -= 5 }) { Text("-5") }
                TextButton(onClick = { annee -= 1 }) { Text("-1") }
                Text(annee.toString(), style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = { annee += 1 }) { Text("+1") }
                TextButton(onClick = { annee += 5 }) { Text("+5") }
            }
            for (ligne in 0..2) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    for (col in 0..3) {
                        val m = ligne * 4 + col + 1
                        val actif = m == mois
                        OutlinedButton(
                            onClick = { mois = m }, modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(
                                horizontal = 2.dp, vertical = 4.dp
                            )
                        ) {
                            Text(
                                text = if (actif) "[${nomsMois[m - 1]}]" else nomsMois[m - 1],
                                style = MaterialTheme.typography.labelSmall, maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }, confirmButton = {
        Button(onClick = { onConfirm(YearMonth.of(annee, mois)) }) { Text("Valider") }
    }, dismissButton = {
        Row {
            TextButton(onClick = { onConfirm(YearMonth.now()) }) { Text("Aujourd'hui") }
            TextButton(onClick = onDismiss) { Text("Annuler") }
        }
    })
}

