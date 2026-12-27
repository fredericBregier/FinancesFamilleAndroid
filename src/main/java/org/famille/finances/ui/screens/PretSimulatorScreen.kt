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
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.famille.finances.metier.dto.Compte
import org.famille.finances.metier.outils.GestionDates
import org.famille.finances.metier.outils.GestionEuros
import org.famille.finances.metier.usecase.CalculPretBancaire
import org.famille.finances.metier.usecase.CalculPretBancaire.ModeCalculPret
import org.famille.finances.metier.usecase.CalculPretBancaire.ResultatSimulationPret
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset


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
    var datePret by remember { mutableStateOf(LocalDate.now()) }
    var afficherDatePicker by remember { mutableStateOf(false) }
    var messageConfirmation by remember { mutableStateOf<String?>(null) }

    val capital = capitalTxt.replace(',', '.').toBigDecimalOrNull() ?: BigDecimal.ZERO
    val mensualite = mensualiteTxt.replace(',', '.').toBigDecimalOrNull() ?: BigDecimal.ZERO
    val taux = tauxTxt.replace(',', '.').toBigDecimalOrNull() ?: BigDecimal.ZERO
    val duree = dureeTxt.toIntOrNull() ?: 0
    val decalage = decalageTxt.toIntOrNull()?.coerceAtLeast(0) ?: 0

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
            OutlinedButton(
                onClick = { afficherDatePicker = true },
                modifier = Modifier.weight(1.3f)
            ) {
                Text(
                    "Date : ${datePret.let { GestionDates.formaterDate(it) }}", maxLines = 1,
                    softWrap = false
                )
            }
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
                    LignePret(
                        "Capital emprunté",
                        "${GestionEuros.formaterMontant(resultat.capitalEmprunte())} €"
                    )
                    if (resultat.decalageMois() > 0) {
                        LignePret(
                            "Intérêts de différé (${resultat.decalageMois()} mois)",
                            "${GestionEuros.formaterMontant(resultat.interetsDiffere())} €"
                        )
                        LignePret(
                            "Capital après différé",
                            "${GestionEuros.formaterMontant(resultat.capitalApresDiffere())} €"
                        )
                    }
                    LignePret(
                        "Mensualité estimée",
                        "${GestionEuros.formaterMontant(resultat.mensualite())} €", bold = true
                    )
                    LignePret("Durée", "${resultat.dureeMois()} mois")
                    LignePret(
                        "Intérêts cumulés (hors assur.)",
                        "${GestionEuros.formaterMontant(resultat.totalInterets())} €"
                    )
                    LignePret(
                        "Total remboursé",
                        "${GestionEuros.formaterMontant(resultat.totalRembourse())} €", bold = true
                    )
                    LignePret(
                        "1er remboursement",
                        resultat.datePremierRemboursement().let { GestionDates.formaterDate(it) }
                    )
                    LignePret(
                        "Fin estimée",
                        resultat.dateFinEstimee().let { GestionDates.formaterDate(it) })
                    LignePret(
                        "Remb. anticipé initial (hors frais)",
                        "${GestionEuros.formaterMontant(resultat.capitalEmprunte())} €"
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
        if (afficherDatePicker) {
            val initialMillis = datePret.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
            val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
            DatePickerDialog(
                onDismissRequest = { afficherDatePicker = false },
                confirmButton = {
                    TextButton(onClick = {
                        val millis = pickerState.selectedDateMillis
                        if (millis != null) {
                            datePret =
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

