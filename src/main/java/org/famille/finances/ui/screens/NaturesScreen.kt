package org.famille.finances.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.famille.finances.configuration.ConfigurationFinancesService
import org.famille.finances.metier.dto.Nature
import org.famille.finances.metier.dto.OperationAffichage
import org.famille.finances.metier.dto.TypeFrequence
import org.famille.finances.metier.dto.TypeTransaction
import org.famille.finances.ui.DetailNatureUiState
import org.famille.finances.ui.ModeAffichageNature
import java.math.BigDecimal
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val IDS_NATURES_TECHNIQUES_MASQUEES = setOf(
    ConfigurationFinancesService.ID_SOLDE_OPERATION,
    ConfigurationFinancesService.ID_PEREQUATION_OPERATION,
    ConfigurationFinancesService.ID_INTERETS_OPERATION
)

private val IDS_NATURES_TECHNIQUES_PROTEGEES = setOf(
    ConfigurationFinancesService.ID_SOLDE_OPERATION,
    ConfigurationFinancesService.ID_PEREQUATION_OPERATION,
    ConfigurationFinancesService.ID_INTERETS_OPERATION,
    ConfigurationFinancesService.ID_VIREMENT_OPERATION
)

private val MOIS_FORMATTER = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.FRENCH)
private val DATE_AFFICHAGE_FORMATTER = DateTimeFormatter.ofPattern("dd-MM-yyyy", Locale.FRANCE)

fun filtrerNaturesLecture(natures: List<Nature>): List<Nature> {
    val vues = mutableSetOf<String>()
    return natures.filter { it.id() !in IDS_NATURES_TECHNIQUES_MASQUEES }.filter { n ->
        val libelle = (n.libelle() ?: "").trim()
        libelle.isNotEmpty() && vues.add(libelle.lowercase(Locale.FRENCH))
    }
}

@Composable
fun NaturesRootScreen(
    natures: List<Nature>,
    detailState: DetailNatureUiState?,
    onSelectNature: (Nature) -> Unit,
    onCloseDetail: () -> Unit,
    onChangeMode: (ModeAffichageNature) -> Unit,
    onChangeMois: (YearMonth) -> Unit,
    modifier: Modifier = Modifier,
    onOperationClick: (OperationAffichage) -> Unit = {},
    editionActif: Boolean = false,
    onCreerNature: () -> Unit = {},
    onEditerNature: (Nature) -> Unit = {}
) {
    if (detailState == null) {
        ListeNaturesScreen(
            natures = natures,
            onSelectNature = onSelectNature,
            modifier = modifier,
            editionActif = editionActif,
            onCreerNature = onCreerNature,
            onEditerNature = onEditerNature
        )
    } else {
        DetailNatureScreen(
            state = detailState,
            onBack = onCloseDetail,
            onChangeMode = onChangeMode,
            onChangeMois = onChangeMois,
            modifier = modifier,
            onOperationClick = onOperationClick,
            editionActif = editionActif
        )
    }
}

@Composable
private fun ListeNaturesScreen(
    natures: List<Nature>,
    onSelectNature: (Nature) -> Unit,
    modifier: Modifier = Modifier,
    editionActif: Boolean = false,
    onCreerNature: () -> Unit = {},
    onEditerNature: (Nature) -> Unit = {}
) {
    val naturesFiltrees = remember(natures) { filtrerNaturesLecture(natures) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Natures", style = MaterialTheme.typography.headlineSmall)
            Text(
                text = if (editionActif) "Édition active" else "Lecture seule",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (editionActif) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.End
            ) {
                Button(onClick = onCreerNature) {
                    Text("Nouvelle nature")
                }
            }
        }

        if (naturesFiltrees.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center
            ) {
                Text("Aucune nature disponible.")
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(naturesFiltrees, key = { it.id() }) { nature ->
                    val estTechnique = nature.id() in IDS_NATURES_TECHNIQUES_PROTEGEES
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectNature(nature) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = nature.libelle(),
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.weight(1f)
                            )
                            if (editionActif && !estTechnique) {
                                IconButton(onClick = { onEditerNature(nature) }) {
                                    Icon(
                                        imageVector = Icons.Outlined.Edit,
                                        contentDescription = "Modifier la nature"
                                    )
                                }
                            }
                            Text(
                                text = "Voir",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailNatureScreen(
    state: DetailNatureUiState,
    onBack: () -> Unit,
    onChangeMode: (ModeAffichageNature) -> Unit,
    onChangeMois: (YearMonth) -> Unit,
    modifier: Modifier = Modifier,
    onOperationClick: (OperationAffichage) -> Unit,
    editionActif: Boolean = false
) {
    val operationsAffichees = remember(
        state.mode, state.operationsMois, state.operationsGlobales
    ) {
        when (state.mode) {
            ModeAffichageNature.PAR_MOIS -> state.operationsMois
            ModeAffichageNature.GLOBAL_SANS_REPETITION -> state.operationsGlobales
        }
    }

    val totalSigne = remember(operationsAffichees) {
        operationsAffichees.fold(BigDecimal.ZERO) { acc, op ->
            val montant = op.montant() ?: BigDecimal.ZERO
            when (op.typeTransaction()) {
                TypeTransaction.RECETTE, TypeTransaction.INTERET -> acc.add(montant)
                TypeTransaction.DEPENSE -> acc.subtract(montant)
                else -> acc
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Retour aux natures"
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = state.nature.libelle(), style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = if (editionActif) "Consultation et édition" else "Consultation uniquement",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = state.mode == ModeAffichageNature.PAR_MOIS,
                onClick = { onChangeMode(ModeAffichageNature.PAR_MOIS) },
                label = { Text("Par mois") })
            FilterChip(
                selected = state.mode == ModeAffichageNature.GLOBAL_SANS_REPETITION,
                onClick = { onChangeMode(ModeAffichageNature.GLOBAL_SANS_REPETITION) },
                label = { Text("Global (sans répétition)") })
        }

        if (state.mode == ModeAffichageNature.PAR_MOIS) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { onChangeMois(state.moisCourant.minusMonths(1)) }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Mois précédent"
                    )
                }
                var afficherSelecteurMois by remember { mutableStateOf(false) }
                Text(
                    text = state.moisCourant.format(MOIS_FORMATTER)
                        .replaceFirstChar { it.titlecase(Locale.FRENCH) },
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier
                        .clickable { afficherSelecteurMois = true }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                )
                if (afficherSelecteurMois) {
                    SelecteurMoisAnneeDialog(
                        moisCourant = state.moisCourant,
                        onDismiss = { afficherSelecteurMois = false },
                        onConfirm = { cible ->
                            afficherSelecteurMois = false
                            onChangeMois(cible)
                        }
                    )
                }
                IconButton(onClick = { onChangeMois(state.moisCourant.plusMonths(1)) }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = "Mois suivant"
                    )
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (state.mode == ModeAffichageNature.PAR_MOIS) {
                        "Total du mois (${operationsAffichees.size})"
                    } else {
                        "Total sans répétition (${operationsAffichees.size})"
                    }, style = MaterialTheme.typography.bodyMedium
                )
                val signeTotal = if (totalSigne > BigDecimal.ZERO) "+" else ""
                val couleurTotal = when {
                    totalSigne > BigDecimal.ZERO -> Color(0xFF2E7D32)
                    totalSigne < BigDecimal.ZERO -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.onSurface
                }
                Text(
                    text = "$signeTotal${totalSigne.toPlainString()} €",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = couleurTotal
                )
            }
        }

        if (state.erreur != null) {
            Text(
                text = state.erreur, color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall
            )
        }

        if (state.chargement) {
            Box(
                modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else if (operationsAffichees.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center
            ) {
                Text("Aucune opération pour cette nature.")
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(
                    items = operationsAffichees,
                    key = { op -> "${op.idCompte()}_${op.id()}_${op.date()}_${op.typeTransaction()}" }
                ) { op ->
                    val editable = estOperationEditableDansNature(op)
                    LigneOperationNatureLecture(
                        operation = op,
                        nomCompte = state.nomsComptesParId[op.idCompte()]
                            ?: "Compte #${op.idCompte()}",
                        afficherFrequence = state.mode == ModeAffichageNature.GLOBAL_SANS_REPETITION,
                        onClick = if (editable) {
                            { onOperationClick(op) }
                        } else {
                            null
                        }
                    )
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
private fun LigneOperationNatureLecture(
    operation: OperationAffichage,
    nomCompte: String,
    afficherFrequence: Boolean,
    onClick: (() -> Unit)? = null
) {
    val signe = when (operation.typeTransaction()) {
        TypeTransaction.RECETTE, TypeTransaction.INTERET -> "+"
        TypeTransaction.DEPENSE -> "-"
        else -> ""
    }
    val dateRef =
        (if (afficherFrequence) (operation.debut() ?: operation.date()) else operation.date())
            .format(DATE_AFFICHAGE_FORMATTER)
    val freqSuffix = if (afficherFrequence && operation.typeFrequence() != TypeFrequence.UNIQUE) {
        " • ${operation.typeFrequence().name} (${operation.frequence()})"
    } else {
        ""
    }

    val rowModifier = Modifier
        .fillMaxWidth()
        .let { base ->
            if (onClick != null) base.clickable(onClick = onClick) else base
        }
        .padding(vertical = 8.dp, horizontal = 4.dp)
    Row(
        modifier = rowModifier,
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = operation.label().ifBlank { "Opération #${operation.id()}" },
                style = MaterialTheme.typography.bodyLarge
            )
            Text(
                text = "$dateRef • $nomCompte$freqSuffix",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        val couleurMontant = when (operation.typeTransaction()) {
            TypeTransaction.DEPENSE -> MaterialTheme.colorScheme.error
            TypeTransaction.RECETTE, TypeTransaction.INTERET -> Color(0xFF2E7D32)
            TypeTransaction.PEREQUATION -> Color(0xFF1565C0)
            null -> MaterialTheme.colorScheme.onSurface
        }
        Text(
            text = "$signe${operation.montant()?.toPlainString() ?: "0"} €",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = couleurMontant
        )
    }
}

private fun estOperationEditableDansNature(op: OperationAffichage): Boolean =
    op.typeTransaction() != TypeTransaction.INTERET &&
            op.typeTransaction() != TypeTransaction.PEREQUATION