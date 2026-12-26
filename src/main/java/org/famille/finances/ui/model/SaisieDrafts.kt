package org.famille.finances.ui.model

import org.famille.finances.metier.dto.TypeFrequence
import org.famille.finances.metier.dto.TypeTransaction
import java.math.BigDecimal
import java.time.LocalDate

data class SaisieOperationDraft(
    val id: Long = 0L,
    val idCompte: Long,
    val idNature: Long = 0L,
    val label: String = "",
    val montantTexte: String = "",
    val typeTransaction: TypeTransaction = TypeTransaction.DEPENSE,
    val typeFrequence: TypeFrequence = TypeFrequence.UNIQUE,
    val frequenceTexte: String = "1",
    val date: LocalDate = LocalDate.now(),
    val dateDebut: LocalDate = date,
    val dateFin: LocalDate? = null
)

data class SaisieAjustementDraft(
    val id: Long = 0L, val idCompte: Long, val libelle: String = "Péréquation",
    val montantReelTexte: String = "", val date: LocalDate = LocalDate.now(),
    val automatique: Boolean = false
)

data class SaisieVirementDraft(
    val idCompteSource: Long, val idCompteCible: Long, val label: String = "Virement",
    val montantTexte: String = "", val date: LocalDate = LocalDate.now(),
    val idNature: Long = org.famille.finances.configuration.ConfigurationFinancesService.ID_VIREMENT_OPERATION,
    val typeFrequence: TypeFrequence = TypeFrequence.UNIQUE,
    val frequenceTexte: String = "1",
    val dateFin: LocalDate? = null
) {
    fun toMontant(): BigDecimal? = montantTexte.replace(',', '.').toBigDecimalOrNull()
}