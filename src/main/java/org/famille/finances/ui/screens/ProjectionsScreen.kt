package org.famille.finances.ui.screens

import android.content.res.Configuration
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import org.famille.finances.metier.dto.Compte
import org.famille.finances.metier.dto.LigneProjectionMensuelle
import org.famille.finances.ui.ModePeriode
import org.famille.finances.ui.ProjectionsUiState
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.format.DateTimeFormatter
import java.util.Locale

private val MOIS_COURT_FORMATTER = DateTimeFormatter.ofPattern("MM/yy", Locale.FRENCH)

private val PALETTE_COMPTES = listOf(
    Color(0xFF00897B),
    Color(0xFFD81B60),
    Color(0xFFFB8C00),
    Color(0xFF5E35B1),
    Color(0xFF039BE5),
    Color(0xFF43A047)
)

private val ZERO_LINE_COLOR = Color(0xFFD32F2F)

private fun formaterEuros(valeur: BigDecimal?): String {
    val arrondi = (valeur ?: BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP)
    return "${arrondi.toPlainString()} €"
}

@Composable
fun ProjectionsScreen(
    state: ProjectionsUiState,
    onToggleCompte: (Long) -> Unit,
    onSelectMode: (ModePeriode) -> Unit,
    onToggleGraphe: (Boolean) -> Unit,
    onActualiser: () -> Unit,
    modifier: Modifier = Modifier,
    onSelectAllComptes: (() -> Unit)? = null,
    onSelectSoloCompte: ((Long) -> Unit)? = null,
    onChangeAnneeCible: ((Int) -> Unit)? = null,
    onChangeNbAnnees: ((Int) -> Unit)? = null
) {
    var modeSolo by remember { mutableStateOf(false) }

    val comptesSelectionnesList = remember(state.comptes, state.comptesSelectionnes) {
        state.comptes.filter { it.id() in state.comptesSelectionnes }
    }
    val comptesPourAffichage = if (comptesSelectionnesList.isNotEmpty()) {
        comptesSelectionnesList
    } else {
        state.comptes
    }

    fun selectionnerEnSolo(compteId: Long) {
        if (onSelectSoloCompte != null) {
            onSelectSoloCompte(compteId)
        } else {
            val dejaSeul =
                state.comptesSelectionnes.size == 1 && compteId in state.comptesSelectionnes
            if (!dejaSeul) {
                state.comptes
                    .filter { it.id() != compteId && it.id() in state.comptesSelectionnes }
                    .forEach { onToggleCompte(it.id()) }
                if (compteId !in state.comptesSelectionnes) {
                    onToggleCompte(compteId)
                }
            }
        }
    }

    val configuration = LocalConfiguration.current
    val estPaysage = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    var graphePleinEcranPaysage by remember { mutableStateOf(false) }

    if (state.afficherGraphe && graphePleinEcranPaysage && !state.chargement && state.lignes.isNotEmpty()) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Graphe projections", style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                OutlinedButton(onClick = { graphePleinEcranPaysage = false }) {
                    Text("Afficher filtres", style = MaterialTheme.typography.labelMedium)
                }
            }
            GrapheProjectionsSection(
                lignes = state.lignes,
                comptes = comptesPourAffichage
            )
        }
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Projections mensuelles", style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            if (state.afficherGraphe) {
                TextButton(onClick = { graphePleinEcranPaysage = true }) {
                    Text("Plein écran")
                }
            }
        }

        // Modes de période (alignés sur ModePeriode Quarkus/JFX)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ModePeriode.entries.forEach { mode ->
                FilterChip(
                    selected = state.modePeriode == mode,
                    onClick = { onSelectMode(mode) },
                    label = { Text(mode.libelle) }
                )
            }
        }

        // Paramètres complémentaires selon le mode
        when (state.modePeriode) {
            ModePeriode.ANNEE_FUTURE -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Année cible :", style = MaterialTheme.typography.bodyMedium)
                    OutlinedButton(
                        onClick = { onChangeAnneeCible?.invoke(state.anneeCible - 1) },
                        enabled = onChangeAnneeCible != null
                    ) { Text("-") }
                    Text(state.anneeCible.toString(), fontWeight = FontWeight.SemiBold)
                    OutlinedButton(
                        onClick = { onChangeAnneeCible?.invoke(state.anneeCible + 1) },
                        enabled = onChangeAnneeCible != null
                    ) { Text("+") }
                }
            }

            ModePeriode.PLURIANNUEL -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Horizon :", style = MaterialTheme.typography.bodyMedium)
                    OutlinedButton(
                        onClick = {
                            onChangeNbAnnees?.invoke(
                                (state.nbAnnees - 1).coerceAtLeast(1)
                            )
                        },
                        enabled = onChangeNbAnnees != null
                    ) { Text("-") }
                    Text("${state.nbAnnees} ans", fontWeight = FontWeight.SemiBold)
                    OutlinedButton(
                        onClick = {
                            onChangeNbAnnees?.invoke(
                                (state.nbAnnees + 1).coerceAtMost(15)
                            )
                        },
                        enabled = onChangeNbAnnees != null
                    ) { Text("+") }
                }
            }

            ModePeriode.FIN_ANNEE_COURANTE -> Unit
        }

        // Filtre comptes : Tous, Solo (1 clic), ou appui long sur un compte
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onSelectAllComptes != null && state.comptes.isNotEmpty()) {
                FilterChip(
                    selected = state.comptesSelectionnes.size == state.comptes.size,
                    onClick = {
                        modeSolo = false
                        onSelectAllComptes()
                    },
                    label = { Text("Tous") }
                )
            }
            if (state.comptes.size > 1) {
                FilterChip(
                    selected = modeSolo,
                    onClick = { modeSolo = !modeSolo },
                    label = { Text("Solo") }
                )
            }
            state.comptes.forEach { compte ->
                val selected = compte.id() in state.comptesSelectionnes
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (selected) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier.combinedClickable(
                        onClick = {
                            if (modeSolo) {
                                selectionnerEnSolo(compte.id())
                            } else {
                                onToggleCompte(compte.id())
                            }
                        },
                        onLongClick = {
                            modeSolo = true
                            selectionnerEnSolo(compte.id())
                        }
                    )
                ) {
                    Text(
                        text = compte.nom(),
                        color = if (selected) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }

        // Bascule Tableau / Graphe + Actualiser
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = !state.afficherGraphe,
                onClick = { onToggleGraphe(false) },
                label = { Text("Tableau") }
            )
            FilterChip(
                selected = state.afficherGraphe,
                onClick = { onToggleGraphe(true) },
                label = { Text("Graphe") }
            )
            Spacer(Modifier.weight(1f))
            Button(onClick = onActualiser, enabled = !state.chargement) {
                Text("Actualiser")
            }
        }

        if (state.erreur != null) {
            Text(
                text = state.erreur,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall
            )
        }

        when {
            state.chargement -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }

            state.lignes.isEmpty() -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Aucune projection disponible. Sélectionnez des comptes puis actualisez.")
                }
            }

            state.afficherGraphe -> {
                GrapheProjectionsSection(
                    lignes = state.lignes,
                    comptes = comptesPourAffichage
                )
            }

            else -> {
                TableauProjectionsSection(
                    lignes = state.lignes,
                    comptes = comptesPourAffichage
                )
            }
        }
    }
}

@Composable
private fun TableauProjectionsSection(
    lignes: List<LigneProjectionMensuelle>,
    comptes: List<Compte>
) {
    val scrollHoriz = rememberScrollState()
    val largeurColonne = 116.dp

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .horizontalScroll(scrollHoriz)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(vertical = 8.dp, horizontal = 4.dp)
        ) {
            Text(
                text = "Mois",
                modifier = Modifier.width(84.dp),
                fontWeight = FontWeight.Bold
            )
            comptes.forEach { compte ->
                Text(
                    text = compte.nom(),
                    modifier = Modifier.width(largeurColonne),
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.End
                )
            }
            Text(
                text = "Total",
                modifier = Modifier.width(largeurColonne),
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.End
            )
        }
        HorizontalDivider()

        LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(lignes, key = { it.mois().toString() }) { ligne ->
                Row(
                    modifier = Modifier
                        .horizontalScroll(scrollHoriz)
                        .padding(vertical = 8.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = ligne.mois().format(MOIS_COURT_FORMATTER),
                        modifier = Modifier.width(84.dp),
                        fontWeight = FontWeight.Medium
                    )
                    comptes.forEach { compte ->
                        Text(
                            text = formaterEuros(ligne.soldePourCompte(compte.id())),
                            modifier = Modifier.width(largeurColonne),
                            textAlign = TextAlign.End
                        )
                    }
                    Text(
                        text = formaterEuros(ligne.soldeGlobal()),
                        modifier = Modifier.width(largeurColonne),
                        textAlign = TextAlign.End,
                        fontWeight = FontWeight.Bold
                    )
                }
                HorizontalDivider()
            }
        }
    }
}

@Composable
private fun GrapheProjectionsSection(
    lignes: List<LigneProjectionMensuelle>,
    comptes: List<Compte>
) {
    var indexSelectionne by remember(lignes) { mutableStateOf(lignes.lastIndex.coerceAtLeast(0)) }
    val totalColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val density = LocalDensity.current

    val seriesComptes = remember(comptes) {
        comptes.mapIndexed { idx, c ->
            c to PALETTE_COMPTES[idx % PALETTE_COMPTES.size]
        }
    }

    val valeursTotales = remember(lignes) { lignes.map { it.soldeGlobal().toFloat() } }
    val toutesValeurs = remember(lignes, comptes) {
        buildList {
            addAll(valeursTotales)
            lignes.forEach { ligne ->
                comptes.forEach { c -> add(ligne.soldePourCompte(c.id()).toFloat()) }
            }
        }
    }

    val minVal = (toutesValeurs.minOrNull() ?: 0f).let { min -> if (min > 0f) 0f else min }
    val maxVal =
        (toutesValeurs.maxOrNull() ?: 1f).let { max -> if (max == minVal) minVal + 1f else max }
    val span = (maxVal - minVal).takeIf { it > 0f } ?: 1f
    val zeroVisible = minVal <= 0f && maxVal >= 0f
    val zeroRatio = if (zeroVisible) (0f - minVal) / span else 0f

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Légende
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LegendePoint(couleur = totalColor, libelle = "Total")
            seriesComptes.forEach { [compte, couleur] ->
                LegendePoint(couleur = couleur, libelle = compte.nom())
            }
            if (zeroVisible) {
                LegendePoint(couleur = ZERO_LINE_COLOR, libelle = "0 €")
            }
        }

        // Point sélectionné (lecture interactive au tap)
        val ligneActive = lignes.getOrNull(indexSelectionne)
        if (ligneActive != null) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Mois ${ligneActive.mois().format(MOIS_COURT_FORMATTER)}",
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Total : ${formaterEuros(ligneActive.soldeGlobal())}",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Bornes Y
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                "Max : ${formaterEuros(BigDecimal.valueOf(maxVal.toDouble()))}",
                style = MaterialTheme.typography.labelSmall
            )
            Text(
                "Min : ${formaterEuros(BigDecimal.valueOf(minVal.toDouble()))}",
                style = MaterialTheme.typography.labelSmall
            )
        }

        // Zone Canvas + repère 0 €
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(250.dp)
                .border(1.dp, gridColor)
        ) {
            val hauteurPx = with(density) { (maxHeight - 16.dp).toPx() }
            val yZeroPx = hauteurPx - (zeroRatio * hauteurPx)
            val yZeroDp = with(density) { yZeroPx.toDp() }

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(8.dp)
                    .pointerInput(lignes.size) {
                        detectTapGestures { offset ->
                            if (lignes.size > 1) {
                                val ratio = (offset.x / size.width).coerceIn(0f, 1f)
                                indexSelectionne = (ratio * lignes.lastIndex)
                                    .toInt()
                                    .coerceIn(0, lignes.lastIndex)
                            }
                        }
                    }
            ) {
                val count = lignes.size
                val stepX = if (count > 1) size.width / (count - 1) else 0f

                // Grille horizontale (3 niveaux)
                listOf(0f, 0.5f, 1f).forEach { frac ->
                    val y = size.height * frac
                    drawLine(
                        color = gridColor.copy(alpha = 0.5f),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1f
                    )
                }

                // Ligne 0 € très visible
                if (zeroVisible) {
                    val yZero = size.height - zeroRatio * size.height
                    drawLine(
                        color = ZERO_LINE_COLOR,
                        start = Offset(0f, yZero),
                        end = Offset(size.width, yZero),
                        strokeWidth = 4f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 10f), 0f)
                    )
                }

                // Courbes par compte
                seriesComptes.forEach { [compte, couleur] ->
                    val path = Path()
                    lignes.forEachIndexed { idx, ligne ->
                        val v = ligne.soldePourCompte(compte.id()).toFloat()
                        val x = idx * stepX
                        val y = size.height - ((v - minVal) / span) * size.height
                        if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    drawPath(path = path, color = couleur, style = Stroke(width = 3f))
                }

                // Courbe Total (plus épaisse)
                val totalPath = Path()
                valeursTotales.forEachIndexed { idx, v ->
                    val x = idx * stepX
                    val y = size.height - ((v - minVal) / span) * size.height
                    if (idx == 0) totalPath.moveTo(x, y) else totalPath.lineTo(x, y)
                }
                drawPath(path = totalPath, color = totalColor, style = Stroke(width = 6f))

                // Repère vertical sur le mois sélectionné
                if (count > 0) {
                    val xSel = indexSelectionne * stepX
                    drawLine(
                        color = totalColor.copy(alpha = 0.45f),
                        start = Offset(xSel, 0f),
                        end = Offset(xSel, size.height),
                        strokeWidth = 2f
                    )
                }
            }

            if (zeroVisible) {
                Surface(
                    color = ZERO_LINE_COLOR,
                    shape = RoundedCornerShape(4.dp),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 10.dp)
                        .offset(
                            y = (yZeroDp - 2.dp).coerceIn(
                                0.dp,
                                (maxHeight - 24.dp).coerceAtLeast(0.dp)
                            )
                        )
                ) {
                    Text(
                        text = "0 €",
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                    )
                }
            }
        }

        // Bornes X
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                lignes.first().mois().format(MOIS_COURT_FORMATTER),
                style = MaterialTheme.typography.labelSmall
            )
            Text(
                lignes.last().mois().format(MOIS_COURT_FORMATTER),
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}

@Composable
private fun LegendePoint(couleur: Color, libelle: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .background(couleur)
        )
        Text(libelle, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
fun RepartitionScreen(
    annee: Int,
    anneesDisponibles: List<Int>,
    totauxParNature: Map<String, BigDecimal>,
    onSelectAnnee: (Int) -> Unit,
    modifier: Modifier = Modifier,
    exclureVirements: Boolean = true,
    onToggleExclureVirements: () -> Unit = {},
    onSelectNature: (String) -> Unit = {}
) {
    val total = totauxParNature.values.fold(BigDecimal.ZERO) { acc, v -> acc.add(v.abs()) }
    val primary = MaterialTheme.colorScheme.primary
    var modeCamembert by remember { mutableStateOf(false) }
    val triees = remember(totauxParNature) {
        totauxParNature.entries.sortedByDescending { it.value.abs() }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Répartition dépenses",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = exclureVirements,
                    onClick = onToggleExclureVirements,
                    label = { Text("Sans vir.", style = MaterialTheme.typography.labelSmall) }
                )
                FilterChip(
                    selected = !modeCamembert,
                    onClick = { modeCamembert = false },
                    label = { Text("Barres", style = MaterialTheme.typography.labelSmall) }
                )
                FilterChip(
                    selected = modeCamembert,
                    onClick = { modeCamembert = true },
                    label = { Text("Camembert", style = MaterialTheme.typography.labelSmall) }
                )
            }
        }

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            anneesDisponibles.forEach { y ->
                FilterChip(
                    selected = y == annee,
                    onClick = { onSelectAnnee(y) },
                    label = { Text(y.toString(), style = MaterialTheme.typography.labelMedium) }
                )
            }
        }

        if (modeCamembert && total.compareTo(BigDecimal.ZERO) > 0) {
            val angles = triees.mapIndexed { idx, entry ->
                val ratio = entry.value.abs().divide(total, 4, RoundingMode.HALF_UP).toFloat()
                Triple(entry, ratio * 360f, PALETTE_COMPTES[idx % PALETTE_COMPTES.size])
            }
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.size(190.dp)) {
                        var startAngle = -90f
                        angles.forEach { [_, sweep, couleur] ->
                            drawArc(
                                color = couleur,
                                startAngle = startAngle,
                                sweepAngle = sweep,
                                useCenter = true
                            )
                            startAngle += sweep
                        }
                    }
                }
                LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(angles, key = { it.first.key }) { [entry, sweep, couleur] ->
                        val pct = (sweep / 360f * 100f)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectNature(entry.key) }
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .background(couleur, RoundedCornerShape(2.dp))
                                )
                                Text(entry.key, style = MaterialTheme.typography.bodyMedium)
                            }
                            Text(
                                "${entry.value} € (${String.format(Locale.FRENCH, "%.1f", pct)} %)",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        HorizontalDivider()
                    }
                }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(triees) { (libelle, montant) ->
                    val ratio = if (total.compareTo(BigDecimal.ZERO) > 0) {
                        montant.abs().divide(total, 4, RoundingMode.HALF_UP).toFloat()
                    } else 0f

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectNature(libelle) }
                            .padding(vertical = 3.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(libelle)
                            Text("$montant €", fontWeight = FontWeight.SemiBold)
                        }
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .padding(top = 4.dp)
                        ) {
                            drawLine(
                                color = primary.copy(alpha = 0.2f),
                                start = Offset(0f, size.height / 2f),
                                end = Offset(size.width, size.height / 2f),
                                strokeWidth = size.height
                            )
                            drawLine(
                                color = primary,
                                start = Offset(0f, size.height / 2f),
                                end = Offset(size.width * ratio, size.height / 2f),
                                strokeWidth = size.height
                            )
                        }
                    }
                }
            }
        }
    }
}