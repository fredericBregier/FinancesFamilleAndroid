package org.famille.finances.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.famille.finances.metier.dto.Compte
import org.famille.finances.metier.usecase.CalculPretBancaire
import org.famille.finances.metier.usecase.CalculPretBancaire.ModeCalculPret
import org.famille.finances.metier.usecase.CalculPretBancaire.ResultatSimulationPret
import java.math.BigDecimal
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val ISO_DATE = DateTimeFormatter.ofPattern("dd-MM-yyyy", Locale.FRANCE)

@Composable
fun PretSimulatorScreen(
    comptesExistant: List<Compte>,
    onCreerCompteEmprunt: (nom: String, resultat: ResultatSimulationPret, compteSourceId: Long?) -> Unit,
    modifier: Modifier = Modifier
) {
    var mode by remember { mutableStateOf(ModeCalculPret.MENSUALITE) }
    var nomPret by remember { mutableStateOf("Nouvel emprunt") }
    var capitalTxt by remember { mutableStateOf("150000") }
    var mensualiteTxt by remember { mutableStateOf("800") }
    var tauxTxt by remember { mutableStateOf("3.5") }
    var dureeTxt by remember { mutableStateOf("240") }
    var decalageTxt by remember { mutableStateOf("0") }
    var datePretTxt by remember { mutableStateOf(LocalDate.now().format(ISO_DATE)) }
    var messageConfirmation by remember { mutableStateOf<String?>(null) }

    val capital = capitalTxt.replace(',', '.').toBigDecimalOrNull() ?: BigDecimal.ZERO
    val mensualite = mensualiteTxt.replace(',', '.').toBigDecimalOrNull() ?: BigDecimal.ZERO
    val taux = tauxTxt.replace(',', '.').toBigDecimalOrNull() ?: BigDecimal.ZERO
    val duree = dureeTxt.toIntOrNull() ?: 0
    val decalage = decalageTxt.toIntOrNull()?.coerceAtLeast(0) ?: 0
    val datePret =
        runCatching { LocalDate.parse(datePretTxt.trim(), ISO_DATE) }.getOrDefault(LocalDate.now())

    val resultat = remember(mode, capital, mensualite, taux, duree, decalage, datePret) {
        when (mode) {
            ModeCalculPret.MENSUALITE ->
                CalculPretBancaire.calculerMensualite(capital, taux, duree, decalage, datePret)

            ModeCalculPret.CAPITAL ->
                CalculPretBancaire.calculerCapital(mensualite, taux, duree, decalage, datePret)

            ModeCalculPret.DUREE ->
                CalculPretBancaire.calculerDuree(capital, mensualite, taux, decalage, datePret)
        }
    }

    val compteSourceParDefaut = remember(comptesExistant) {
        comptesExistant.firstOrNull { it.type().name == "COURANT" }?.id()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            "Simulateur de prêt bancaire",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ModeCalculPret.entries.forEach { m ->
                FilterChip(
                    selected = mode == m,
                    onClick = { mode = m },
                    label = { Text(m.libelle(), style = MaterialTheme.typography.labelMedium) }
                )
            }
        }

        if (mode != ModeCalculPret.CAPITAL) {
            OutlinedTextField(
                value = capitalTxt,
                onValueChange = { capitalTxt = it },
                label = { Text("Montant emprunté (€)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
        }
        if (mode != ModeCalculPret.MENSUALITE) {
            OutlinedTextField(
                value = mensualiteTxt,
                onValueChange = { mensualiteTxt = it },
                label = { Text("Mensualité souhaitée (€)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = tauxTxt,
                onValueChange = { tauxTxt = it },
                label = { Text("Taux annuel (%)") },
                modifier = Modifier.weight(1f),
                singleLine = true
            )
            if (mode != ModeCalculPret.DUREE) {
                OutlinedTextField(
                    value = dureeTxt,
                    onValueChange = { dureeTxt = it },
                    label = { Text("Durée (mois)") },
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = datePretTxt,
                onValueChange = { datePretTxt = it },
                label = { Text("Date du prêt (AAAA-MM-JJ)") },
                modifier = Modifier.weight(1.3f),
                singleLine = true
            )
            OutlinedTextField(
                value = decalageTxt,
                onValueChange = { decalageTxt = it },
                label = { Text("Différé (mois)") },
                modifier = Modifier.weight(0.7f),
                singleLine = true
            )
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (!resultat.valide()) {
                    Text(
                        resultat.messageErreur() ?: "Paramètres invalides.",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else {
                    Text(
                        "Résultat de la simulation",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    HorizontalDivider(Modifier.padding(vertical = 2.dp))
                    LignePret("Capital emprunté", "${resultat.capitalEmprunte()} €")
                    if (resultat.decalageMois() > 0) {
                        LignePret(
                            "Intérêts de différé (${resultat.decalageMois()} mois)",
                            "${resultat.interetsDiffere()} €"
                        )
                        LignePret("Capital après différé", "${resultat.capitalApresDiffere()} €")
                    }
                    LignePret("Mensualité estimée", "${resultat.mensualite()} €", bold = true)
                    LignePret("Durée", "${resultat.dureeMois()} mois")
                    LignePret("Intérêts cumulés (hors assur.)", "${resultat.totalInterets()} €")
                    LignePret("Total remboursé", "${resultat.totalRembourse()} €", bold = true)
                    LignePret(
                        "1er remboursement", resultat.datePremierRemboursement().format(ISO_DATE)
                    )
                    LignePret("Fin estimée", resultat.dateFinEstimee().format(ISO_DATE))
                    LignePret(
                        "Remb. anticipé initial (hors frais)", "${resultat.capitalEmprunte()} €"
                    )
                }
            }
        }

        if (resultat.valide()) {
            OutlinedTextField(
                value = nomPret,
                onValueChange = { nomPret = it },
                label = { Text("Nom du compte Emprunt à créer") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Button(
                onClick = {
                    val label = nomPret.trim().ifEmpty { "Emprunt" }
                    onCreerCompteEmprunt(label, resultat, compteSourceParDefaut)
                    messageConfirmation =
                        "Compte Emprunt « $label » créé (${resultat.capitalEmprunte()} €)."
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Créer ce compte Emprunt")
            }
            messageConfirmation?.let {
                Text(
                    it,
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun LignePret(label: String, valeur: String, bold: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall)
        Text(
            valeur,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium
        )
    }
}
