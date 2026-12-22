package org.famille.finances.ui.model

import org.famille.finances.metier.dto.OperationAffichage
import org.famille.finances.metier.dto.Perequation
import org.famille.finances.metier.dto.VirementAffichage

sealed interface FeuilleCompte {
    data class OperationForm(
        val initial: OperationAffichage? = null
    ) : FeuilleCompte

    data class AjustementForm(
        val initial: Perequation? = null
    ) : FeuilleCompte

    data class VirementForm(
        val initial: VirementAffichage? = null
    ) : FeuilleCompte
}