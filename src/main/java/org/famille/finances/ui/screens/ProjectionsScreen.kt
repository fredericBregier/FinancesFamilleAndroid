package org.famille.finances.ui.screens

import android.content.ContentValues
import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.graphics.toColorInt
import org.famille.finances.metier.dto.Compte
import org.famille.finances.metier.dto.LigneProjectionMensuelle
import org.famille.finances.metier.outils.GestionDates
import org.famille.finances.metier.outils.GestionEuros
import org.famille.finances.ui.ModePeriode
import org.famille.finances.ui.ProjectionsUiState
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.util.Locale


private val PALETTE_COMPTES = listOf(
    Color(0xFF00897B),
    Color(0xFFD81B60),
    Color(0xFFFB8C00),
    Color(0xFF5E35B1),
    Color(0xFF039BE5),
    Color(0xFF43A047)
)

private val ZERO_LINE_COLOR = Color(0xFFD32F2F)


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
    onChangeNbAnnees: ((Int) -> Unit)? = null,
    onToggleGranularite: (Boolean) -> Unit = {}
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

    var graphePleinEcranPaysage by remember { mutableStateOf(false) }
    val context = LocalContext.current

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
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = {
                        val uri = exporterGraphePng(context, state.lignes, comptesPourAffichage)
                        Toast.makeText(
                            context,
                            if (uri != null) "Graphe exporté dans Images/Finances" else "Export impossible",
                            Toast.LENGTH_SHORT
                        ).show()
                    }) {
                        Text("Export PNG", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(onClick = { graphePleinEcranPaysage = false }) {
                        Text("Afficher filtres", style = MaterialTheme.typography.labelMedium)
                    }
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
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        enabled = !state.chargement && state.lignes.isNotEmpty(),
                        onClick = {
                            val uri = exporterGraphePng(context, state.lignes, comptesPourAffichage)
                            Toast.makeText(
                                context,
                                if (uri != null) "Graphe exporté dans Images/Finances" else "Export impossible",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    ) {
                        Text("Export PNG")
                    }
                    TextButton(onClick = { graphePleinEcranPaysage = true }) {
                        Text("Plein écran")
                    }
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

        // Granularité : Mensuel / Annuel
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = !state.modeAnnuel,
                onClick = { onToggleGranularite(false) },
                label = { Text("Mensuel") }
            )
            FilterChip(
                selected = state.modeAnnuel,
                onClick = { onToggleGranularite(true) },
                label = { Text("Annuel") }
            )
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
                var horizonMenuOuvert by remember { mutableStateOf(false) }
                val optionsAnnees = remember { (1..50).toList() }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Horizon :", style = MaterialTheme.typography.bodyMedium)
                    Box {
                        OutlinedButton(
                            onClick = { horizonMenuOuvert = true },
                            enabled = onChangeNbAnnees != null
                        ) {
                            Text("${state.nbAnnees} ans", fontWeight = FontWeight.SemiBold)
                        }
                        DropdownMenu(
                            expanded = horizonMenuOuvert,
                            onDismissRequest = { horizonMenuOuvert = false }
                        ) {
                            optionsAnnees.forEach { nb ->
                                DropdownMenuItem(
                                    text = { Text("$nb ans") },
                                    onClick = {
                                        onChangeNbAnnees?.invoke(nb)
                                        horizonMenuOuvert = false
                                    }
                                )
                            }
                        }
                    }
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
    comptes: List<Compte>,
    modeAnnuel: Boolean = false
) {
    val scrollHoriz = rememberScrollState()
    val largeurColonne = 116.dp

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(vertical = 8.dp, horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Mois",
                modifier = Modifier.width(84.dp),
                fontWeight = FontWeight.Bold
            )
            Row(modifier = Modifier.horizontalScroll(scrollHoriz)) {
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
        }
        HorizontalDivider()

        LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(lignes, key = { it.mois().toString() }) { ligne ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (modeAnnuel) {
                            ligne.mois().year.toString()
                        } else {
                            ligne.mois().let { GestionDates.formaterMoisCourt(it) }
                        },
                        modifier = Modifier.width(84.dp),
                        fontWeight = FontWeight.Medium
                    )
                    val bgRouge = Color(0xFFFDE8E8)
                    val texteRouge = Color(0xFF9B1C1C)
                    val bgAmbre = Color(0xFFFEF3C7)
                    val texteAmbre = Color(0xFF92400E)
                    Row(modifier = Modifier.horizontalScroll(scrollHoriz)) {
                        comptes.forEach { compte ->
                            val montant = ligne.soldePourCompte(compte.id())
                            val estNegatif = montant.compareTo(BigDecimal.ZERO) < 0
                            val estPassageNegatif =
                                !estNegatif && ligne.aPassageNegatif(compte.id())
                            val [bg, fg, styleFont] = when {
                                estNegatif -> Triple(bgRouge, texteRouge, FontStyle.Normal)
                                estPassageNegatif -> Triple(bgAmbre, texteAmbre, FontStyle.Italic)
                                else -> Triple(
                                    Color.Transparent, MaterialTheme.colorScheme.onSurface,
                                    FontStyle.Normal
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .width(largeurColonne)
                                    .background(bg, RoundedCornerShape(4.dp))
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                                contentAlignment = Alignment.CenterEnd
                            ) {
                                Text(
                                    text = GestionEuros.formaterEuros(montant),
                                    color = fg,
                                    fontStyle = styleFont,
                                    fontWeight = if (estNegatif || estPassageNegatif) FontWeight.SemiBold else FontWeight.Normal,
                                    textAlign = TextAlign.End
                                )
                            }
                        }
                        val total = ligne.soldeGlobal()
                        val totalNegatif = total.compareTo(BigDecimal.ZERO) < 0
                        val totalPassageNegatif = !totalNegatif && ligne.globalPassageNegatif()
                        val [bgTotal, fgTotal, styleTotal] = when {
                            totalNegatif -> Triple(bgRouge, texteRouge, FontStyle.Normal)
                            totalPassageNegatif -> Triple(bgAmbre, texteAmbre, FontStyle.Italic)
                            else -> Triple(
                                Color.Transparent, MaterialTheme.colorScheme.onSurface,
                                FontStyle.Normal
                            )
                        }
                        Box(
                            modifier = Modifier
                                .width(largeurColonne)
                                .background(bgTotal, RoundedCornerShape(4.dp))
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            contentAlignment = Alignment.CenterEnd
                        ) {
                            Text(
                                text = GestionEuros.formaterEuros(total),
                                color = fgTotal,
                                fontStyle = styleTotal,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.End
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
                        text = "Mois ${
                            ligneActive.mois().let { GestionDates.formaterMoisCourt(it) }
                        }",
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Total : ${GestionEuros.formaterEuros(ligneActive.soldeGlobal())}",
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
                "Max : ${GestionEuros.formaterEuros(BigDecimal.valueOf(maxVal.toDouble()))}",
                style = MaterialTheme.typography.labelSmall
            )
            Text(
                "Min : ${GestionEuros.formaterEuros(BigDecimal.valueOf(minVal.toDouble()))}",
                style = MaterialTheme.typography.labelSmall
            )
        }

        // Zone Canvas + repère 0 €
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .heightIn(min = 260.dp)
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
                lignes.first().mois().let { GestionDates.formaterMoisCourt(it) },
                style = MaterialTheme.typography.labelSmall
            )
            Text(
                lignes.last().mois().let { GestionDates.formaterMoisCourt(it) },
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
    val estPaysage = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val anneeCourante = remember { LocalDate.now().year }
    val anneeMin = anneeCourante - 5
    val anneeMax = anneeCourante + 100
    val listeAnnees = remember(anneesDisponibles, anneeCourante) {
        (anneeMin..anneeMax).toList()
    }
    var menuAnneeOuvert by remember { mutableStateOf(false) }
    val contextRep = LocalContext.current
    val compactPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (estPaysage) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Répart.",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false
                )
                FilterChip(
                    selected = exclureVirements,
                    onClick = onToggleExclureVirements,
                    label = {
                        Text(
                            "Sans vir.",
                            maxLines = 1,
                            softWrap = false,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                )
                FilterChip(
                    selected = !modeCamembert,
                    onClick = { modeCamembert = false },
                    label = {
                        Text(
                            "Barres",
                            maxLines = 1,
                            softWrap = false,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                )
                FilterChip(
                    selected = modeCamembert,
                    onClick = { modeCamembert = true },
                    label = {
                        Text(
                            "Camemb.",
                            maxLines = 1,
                            softWrap = false,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                )
                OutlinedButton(
                    onClick = { if (annee > anneeMin) onSelectAnnee(annee - 1) },
                    enabled = annee > anneeMin,
                    contentPadding = compactPadding
                ) {
                    Text(
                        "-", maxLines = 1, softWrap = false,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
                Box {
                    OutlinedButton(
                        onClick = { menuAnneeOuvert = true },
                        contentPadding = compactPadding
                    ) {
                        Text(
                            "$annee", maxLines = 1, softWrap = false,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    DropdownMenu(
                        expanded = menuAnneeOuvert,
                        onDismissRequest = { menuAnneeOuvert = false }
                    ) {
                        listeAnnees.forEach { y ->
                            DropdownMenuItem(
                                text = { Text(y.toString()) },
                                onClick = {
                                    onSelectAnnee(y)
                                    menuAnneeOuvert = false
                                }
                            )
                        }
                    }
                }
                OutlinedButton(
                    onClick = { if (annee < anneeMax) onSelectAnnee(annee + 1) },
                    enabled = annee < anneeMax,
                    contentPadding = compactPadding
                ) {
                    Text(
                        "+", maxLines = 1, softWrap = false,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
                OutlinedButton(
                    onClick = {
                        val uri = exporterRepartitionPng(
                            contextRep, annee, exclureVirements, modeCamembert, totauxParNature
                        )
                        Toast.makeText(
                            contextRep,
                            if (uri != null) "Répartition exportée dans Images/Finances" else "Export impossible",
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    contentPadding = compactPadding
                ) {
                    Text(
                        "PNG", maxLines = 1, softWrap = false,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Répart.",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false
                )
                FilterChip(
                    selected = exclureVirements,
                    onClick = onToggleExclureVirements,
                    label = {
                        Text(
                            "Sans vir.", maxLines = 1, softWrap = false,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                )
                FilterChip(
                    selected = !modeCamembert,
                    onClick = { modeCamembert = false },
                    label = {
                        Text(
                            "Barres", maxLines = 1, softWrap = false,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                )
                FilterChip(
                    selected = modeCamembert,
                    onClick = { modeCamembert = true },
                    label = {
                        Text(
                            "Camemb.", maxLines = 1, softWrap = false,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = { if (annee > anneeMin) onSelectAnnee(annee - 1) },
                    enabled = annee > anneeMin,
                    contentPadding = compactPadding
                ) {
                    Text("-", maxLines = 1, softWrap = false)
                }
                Box {
                    OutlinedButton(
                        onClick = { menuAnneeOuvert = true },
                        contentPadding = compactPadding
                    ) {
                        Text("$annee", maxLines = 1, softWrap = false)
                    }
                    DropdownMenu(
                        expanded = menuAnneeOuvert,
                        onDismissRequest = { menuAnneeOuvert = false }
                    ) {
                        listeAnnees.forEach { y ->
                            DropdownMenuItem(
                                text = { Text(y.toString()) },
                                onClick = {
                                    onSelectAnnee(y)
                                    menuAnneeOuvert = false
                                }
                            )
                        }
                    }
                }
                OutlinedButton(
                    onClick = { if (annee < anneeMax) onSelectAnnee(annee + 1) },
                    enabled = annee < anneeMax,
                    contentPadding = compactPadding
                ) {
                    Text("+", maxLines = 1, softWrap = false)
                }
                OutlinedButton(
                    onClick = {
                        val uri = exporterRepartitionPng(
                            contextRep, annee, exclureVirements, modeCamembert, totauxParNature
                        )
                        Toast.makeText(
                            contextRep,
                            if (uri != null) "Répartition exportée dans Images/Finances" else "Export impossible",
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    contentPadding = compactPadding
                ) {
                    Text(
                        "PNG", maxLines = 1, softWrap = false,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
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
                                "${GestionEuros.formaterMontant(entry.value)} € (${
                                    String.format(
                                        Locale.FRENCH, "%.1f", pct
                                    )
                                } %)",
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
                            Text(
                                "${GestionEuros.formaterMontant(montant)} €",
                                fontWeight = FontWeight.SemiBold
                            )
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

fun exporterGraphePng(
    context: Context,
    lignes: List<LigneProjectionMensuelle>,
    comptes: List<Compte>,
    titre: String = "Projections mensuelles"
): Uri? {
    if (lignes.isEmpty()) return null
    val width = 1600
    val height = 960
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bitmap)
    canvas.drawColor(android.graphics.Color.WHITE)

    val pad = 48f
    val titleY = pad + 36f
    val legendLineHeight = 40f
    val legendStartY = titleY + 52f
    val chartLeft = pad + 110f
    val chartRight = width - pad

    // Titre
    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = "#111827".toColorInt()
        textSize = 36f
        isFakeBoldText = true
    }
    canvas.drawText(titre, pad, titleY, titlePaint)

    // Légende (Total + comptes, retour à la ligne automatique si besoin)
    val palette = listOf(
        0xFF00897B, 0xFFD81B60, 0xFFFB8C00, 0xFF5E35B1, 0xFF039BE5, 0xFF43A047
    )
    val legendPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = "#1F2937".toColorInt()
        textSize = 24f
    }
    var lx = pad
    var ly = legendStartY
    var legendRows = 1
    fun drawLegendItem(colorInt: Int, label: String) {
        val itemWidth = 30f + legendPaint.measureText(label) + 48f
        if (lx > pad && lx + itemWidth > width - pad) {
            lx = pad
            ly += legendLineHeight
            legendRows++
        }
        val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorInt }
        canvas.drawRect(lx, ly - 18f, lx + 22f, ly + 4f, boxPaint)
        canvas.drawText(label, lx + 30f, ly + 2f, legendPaint)
        lx += itemWidth
    }
    drawLegendItem("#1E40AF".toColorInt(), "Total")
    comptes.forEachIndexed { i, c ->
        drawLegendItem(palette[i % palette.size].toInt(), c.nom())
    }

    val chartTop = legendStartY + (legendRows * legendLineHeight) + 24f
    val chartBottom = height - pad - 48f

    // Bornes Y
    val totals = lignes.map { it.soldeGlobal().toFloat() }
    val allVals = buildList {
        addAll(totals)
        lignes.forEach { l -> comptes.forEach { c -> add(l.soldePourCompte(c.id()).toFloat()) } }
    }
    val minVal = (allVals.minOrNull() ?: 0f).coerceAtMost(0f)
    val maxVal = (allVals.maxOrNull() ?: 1f).let { if (it == minVal) minVal + 1f else it }
    val span = (maxVal - minVal).coerceAtLeast(1f)

    fun mapY(v: Float): Float = chartBottom - ((v - minVal) / span) * (chartBottom - chartTop)
    val stepX = if (lignes.size > 1) (chartRight - chartLeft) / (lignes.size - 1) else 0f

    // Cadre + ligne 0 €
    val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = "#CBD5E1".toColorInt()
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }
    canvas.drawRect(chartLeft, chartTop, chartRight, chartBottom, gridPaint)

    if (minVal <= 0f && maxVal >= 0f) {
        val zeroPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = "#DC2626".toColorInt()
            strokeWidth = 3f
            pathEffect = DashPathEffect(floatArrayOf(16f, 10f), 0f)
        }
        val y0 = mapY(0f)
        canvas.drawLine(chartLeft, y0, chartRight, y0, zeroPaint)
    }

    // Courbes comptes
    comptes.forEachIndexed { i, c ->
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette[i % palette.size].toInt()
            style = Paint.Style.STROKE
            strokeWidth = 4f
        }
        val path = android.graphics.Path()
        lignes.forEachIndexed { idx, l ->
            val x = chartLeft + idx * stepX
            val y = mapY(l.soldePourCompte(c.id()).toFloat())
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        canvas.drawPath(path, p)
    }

    // Courbe Total
    val totalPath = android.graphics.Path()
    totals.forEachIndexed { idx, v ->
        val x = chartLeft + idx * stepX
        val y = mapY(v)
        if (idx == 0) totalPath.moveTo(x, y) else totalPath.lineTo(x, y)
    }
    canvas.drawPath(totalPath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = "#1E40AF".toColorInt()
        style = Paint.Style.STROKE
        strokeWidth = 7f
    })

    // Sauvegarde PNG dans MediaStore/Pictures/Finances
    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, "projections_${System.currentTimeMillis()}.png")
        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
        put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Finances")
    }
    val resolver = context.contentResolver
    val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return null
    resolver.openOutputStream(uri)?.use { out ->
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
    }
    return uri
}

fun exporterRepartitionPng(
    context: Context,
    annee: Int,
    exclureVirements: Boolean,
    modeCamembert: Boolean,
    totauxParNature: Map<String, BigDecimal>
): Uri? {
    if (totauxParNature.isEmpty()) return null
    val width = 1600
    val height = 960
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bitmap)
    canvas.drawColor(android.graphics.Color.WHITE)

    val pad = 48f
    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = "#111827".toColorInt()
        textSize = 34f
        isFakeBoldText = true
    }
    val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = "#4B5563".toColorInt()
        textSize = 24f
    }
    val sousTitre = if (exclureVirements) "Sans virements" else "Tous mouvements"
    val modeLabel = if (modeCamembert) "Camembert" else "Barres"
    canvas.drawText("Répartition $annee — $modeLabel ($sousTitre)", pad, pad + 32f, titlePaint)

    val triees = totauxParNature.entries.sortedByDescending { it.value.abs() }
    val total = triees.fold(BigDecimal.ZERO) { acc, e -> acc.add(e.value.abs()) }
    canvas.drawText(
        "Total : ${GestionEuros.formaterEuros(total)}",
        pad,
        pad + 68f,
        subPaint
    )

    val palette = listOf(
        "#1E40AF".toColorInt(),
        "#00897B".toColorInt(),
        "#D81B60".toColorInt(),
        "#FB8C00".toColorInt(),
        "#5E35B1".toColorInt(),
        "#039BE5".toColorInt(),
        "#43A047".toColorInt(),
        "#6D4C41".toColorInt()
    )

    val top = pad + 104f
    val bottom = height - pad - 24f
    val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = "#1F2937".toColorInt()
        textSize = 24f
    }
    val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = "#111827".toColorInt()
        textSize = 24f
        isFakeBoldText = true
        textAlign = Paint.Align.RIGHT
    }

    if (modeCamembert && total.compareTo(BigDecimal.ZERO) > 0) {
        val radius = ((bottom - top) * 0.42f).coerceAtMost(320f)
        val cx = pad + radius + 36f
        val cy = (top + bottom) / 2f
        val rect = android.graphics.RectF(cx - radius, cy - radius, cx + radius, cy + radius)
        var startAngle = -90f
        triees.forEachIndexed { i, entry ->
            val sweep = entry.value.abs()
                .multiply(BigDecimal(360))
                .divide(total, 4, RoundingMode.HALF_UP)
                .toFloat()
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette[i % palette.size]
                style = Paint.Style.FILL
            }
            canvas.drawArc(rect, startAngle, sweep, true, p)
            startAngle += sweep
        }

        var ly = top + 20f
        val lx = cx + radius + 72f
        triees.take(18).forEachIndexed { i, entry ->
            if (ly > bottom - 20f) return@forEachIndexed
            val swatch = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette[i % palette.size] }
            canvas.drawRect(lx, ly - 18f, lx + 24f, ly + 4f, swatch)
            val pct = total.takeIf { it.compareTo(BigDecimal.ZERO) > 0 }?.let {
                entry.value.abs().multiply(BigDecimal(100)).divide(it, 1, RoundingMode.HALF_UP)
            } ?: BigDecimal.ZERO
            canvas.drawText("${entry.key} (${pct}%)", lx + 36f, ly + 2f, labelPaint)
            canvas.drawText(GestionEuros.formaterEuros(entry.value), width - pad, ly + 2f, valPaint)
            ly += 42f
        }
    } else {
        val maxVal =
            triees.firstOrNull()?.value?.abs()?.coerceAtLeast(BigDecimal.ONE) ?: BigDecimal.ONE
        val barAreaLeft = pad + 340f
        val barAreaRight = width - pad - 220f
        val barAreaWidth = (barAreaRight - barAreaLeft).coerceAtLeast(100f)
        val rowCount = triees.size.coerceAtLeast(1)
        val rowH = ((bottom - top) / rowCount).coerceAtMost(56f)

        triees.forEachIndexed { i, entry ->
            val yCenter = top + i * rowH + rowH / 2f
            if (yCenter > bottom) return@forEachIndexed
            val lib = if (entry.key.length > 26) entry.key.take(25) + "…" else entry.key
            canvas.drawText(lib, pad, yCenter + 8f, labelPaint)

            val ratio = entry.value.abs().divide(maxVal, 4, RoundingMode.HALF_UP).toFloat()
            val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette[i % palette.size] }
            val barTop = yCenter - (rowH * 0.32f)
            val barBottom = yCenter + (rowH * 0.32f)
            canvas.drawRect(
                barAreaLeft, barTop, barAreaLeft + barAreaWidth * ratio, barBottom, barPaint
            )

            canvas.drawText(
                GestionEuros.formaterEuros(entry.value), width - pad, yCenter + 8f, valPaint
            )
        }
    }

    val values = ContentValues().apply {
        put(
            MediaStore.Images.Media.DISPLAY_NAME,
            "repartition_${annee}_${System.currentTimeMillis()}.png"
        )
        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
        put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Finances")
    }
    val resolver = context.contentResolver
    val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return null
    resolver.openOutputStream(uri)?.use { out ->
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
    }
    return uri
}