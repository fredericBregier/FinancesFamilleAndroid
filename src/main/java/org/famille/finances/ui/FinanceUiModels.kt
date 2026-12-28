package org.famille.finances.ui

import org.famille.finances.metier.dto.Compte
import org.famille.finances.metier.dto.LigneProjectionMensuelle
import org.famille.finances.metier.dto.Nature
import org.famille.finances.metier.dto.OperationAffichage
import org.famille.finances.metier.dto.Perequation
import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth

enum class ModeAffichageNature {
    PAR_MOIS, GLOBAL_SANS_REPETITION
}

enum class ModePeriode(val libelle: String) {
    FIN_ANNEE_COURANTE("Jusqu'à fin d'année courante"), ANNEE_FUTURE("Année cible"), PLURIANNUEL(
        "Pluriannuel (à partir de ce mois)"
    )
}

data class DetailCompteUiState(
    val compte: Compte, val moisCourant: YearMonth, val dernierePerequation: Perequation?,
    val operations: List<OperationAffichage> = emptyList(),
    val nomsNaturesParId: Map<Long, String> = emptyMap(), val recettesAnnuelles: BigDecimal? = null,
    val depensesAnnuelles: BigDecimal? = null, val vueAnnuelle: Boolean = false,
    val chargement: Boolean = false, val erreur: String? = null
)

data class DetailNatureUiState(
    val nature: Nature, val mode: ModeAffichageNature = ModeAffichageNature.PAR_MOIS,
    val moisCourant: YearMonth = YearMonth.now(),
    val operationsMois: List<OperationAffichage> = emptyList(),
    val operationsGlobales: List<OperationAffichage> = emptyList(),
    val nomsComptesParId: Map<Long, String> = emptyMap(),
    val totauxParCompte: Map<Long, BigDecimal> = emptyMap(), val chargement: Boolean = false,
    val erreur: String? = null
)

data class ProjectionsUiState(
    val comptes: List<Compte> = emptyList(), val comptesSelectionnes: Set<Long> = emptySet(),
    val modePeriode: ModePeriode = ModePeriode.FIN_ANNEE_COURANTE,
    val anneeCible: Int = LocalDate.now().year + 1, val nbAnnees: Int = 3,
    val afficherGraphe: Boolean = false, val lignes: List<LigneProjectionMensuelle> = emptyList(),
    val chargement: Boolean = false, val erreur: String? = null,
    val modeAnnuel: Boolean = false
)
