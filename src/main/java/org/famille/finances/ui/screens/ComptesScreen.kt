package org.famille.finances.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.outlined.Edit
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.famille.finances.metier.dto.Compte
import org.famille.finances.metier.dto.OperationAffichage
import org.famille.finances.metier.dto.TypeFrequence
import org.famille.finances.metier.dto.TypeTransaction
import org.famille.finances.ui.DetailCompteUiState
import org.famille.finances.ui.model.CompteResumeUi
import org.famille.finances.ui.model.OperationLigneUi
import java.math.BigDecimal
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val MOIS_FORMATTER = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.FRENCH)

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
    comptes: List<CompteResumeUi>,
    detailState: DetailCompteUiState?,
    onSelectCompte: (Long) -> Unit,
    onCloseDetail: () -> Unit,
    onChangeMois: (YearMonth) -> Unit,
    onOperationClick: (OperationAffichage) -> Unit,
    onNouvelleOperation: () -> Unit,
    onNouveauVirement: () -> Unit,
    onNouvellePerequation: () -> Unit,
    modifier: Modifier = Modifier,
    onVoirTaux: (Compte) -> Unit = {},
    editionActif: Boolean = false,
    onEditerCompte: (Compte) -> Unit = {}
) {
    if (detailState == null) {
        ListeComptesScreen(
            comptes = comptes,
            onSelectCompte = onSelectCompte,
            onVoirTaux = onVoirTaux,
            modifier = modifier,
            editionActif = editionActif,
            onEditerCompte = onEditerCompte
        )
    } else {
        DetailCompteScreen(
            state = detailState,
            onBack = onCloseDetail,
            onChangeMois = onChangeMois,
            onOperationClick = onOperationClick,
            onNouvelleOperation = onNouvelleOperation,
            onNouveauVirement = onNouveauVirement,
            onNouvellePerequation = onNouvellePerequation,
            modifier = modifier
        )
    }
}

@Composable
private fun ListeComptesScreen(
    comptes: List<CompteResumeUi>,
    onSelectCompte: (Long) -> Unit,
    onVoirTaux: (Compte) -> Unit,
    modifier: Modifier = Modifier,
    editionActif: Boolean = false,
    onEditerCompte: (Compte) -> Unit = {}
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text("Comptes", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(12.dp))

        if (comptes.isEmpty()) {
            Text(
                "Aucun compte en base.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            return
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(comptes, key = { it.compte.id() }) { item ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectCompte(item.compte.id()) }
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                item.compte.nom(),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            if (editionActif) {
                                IconButton(onClick = { onEditerCompte(item.compte) }) {
                                    Icon(
                                        imageVector = Icons.Outlined.Edit,
                                        contentDescription = "Modifier le compte"
                                    )
                                }
                            }
                            Text(
                                "${item.soldeActuel} €",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Type : ${item.compte.type().name} • Init : ${item.compte.balanceInitial()} €",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(6.dp))
                        val deltaVal = item.deltaAnnuel?.delta() ?: BigDecimal.ZERO
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    "Delta annuel : $deltaVal €",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                item.deltaAnnuel?.dateDerniereCorrection()?.let { ref ->
                                    Text(
                                        "Réf : $ref",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            val hasTaux = !item.compte.tauxInterets().isNullOrEmpty()
                            if (hasTaux || editionActif) {
                                TextButton(
                                    onClick = { onVoirTaux(item.compte) }
                                ) {
                                    Text(if (hasTaux) "Taux" else "+ Taux")
                                }
                            }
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
    onNouveauVirement: () -> Unit, onNouvellePerequation: () -> Unit, modifier: Modifier = Modifier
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
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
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
                            "Péréqu. : ${p.montantReel()} € (${p.date()})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            TextButton(onClick = { afficherCalculatrice = !afficherCalculatrice }) {
                Text(if (afficherCalculatrice) "Masquer solde" else "Solde")
            }
        }

        // Sélecteur de mois compact (uniquement dans le détail d'un compte)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 0.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { onChangeMois(state.moisCourant.minusMonths(1)) },
                modifier = Modifier.height(36.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Mois précédent")
            }
            Text(
                state.moisCourant.format(MOIS_FORMATTER)
                    .replaceFirstChar { it.titlecase(Locale.FRENCH) },
                style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium
            )
            IconButton(
                onClick = { onChangeMois(state.moisCourant.plusMonths(1)) },
                modifier = Modifier.height(36.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Mois suivant")
            }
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
                    "Solde calculé en fin de mois : $soldeFinMois €",
                    modifier = Modifier.padding(12.dp), fontWeight = FontWeight.SemiBold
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
                    append("${op.date()} • ${op.typeTransaction().name}")
                    if (!nomNature.isNullOrBlank()) {
                        append(" • $nomNature")
                    }
                    append(virementTag)
                    if (freqLabel != null) {
                        append(" • $freqLabel")
                    }
                }
                Row(
                    modifier = Modifier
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
                        Text("${op.montant()} €", fontWeight = FontWeight.SemiBold)
                        Text(
                            "Solde : ${ligne.soldeApres} €",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                HorizontalDivider()
            }
        }
    }
}