package org.famille.finances.ui.model

import org.famille.finances.metier.dto.Compte
import org.famille.finances.metier.dto.ResultatDeltaAnnuel
import java.math.BigDecimal

data class CompteResumeUi(
    val compte: Compte, val soldeActuel: BigDecimal, val deltaAnnuel: ResultatDeltaAnnuel?
)
