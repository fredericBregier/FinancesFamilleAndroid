package org.famille.finances.ui.model

import org.famille.finances.metier.dto.OperationAffichage
import java.math.BigDecimal

data class OperationLigneUi(
    val operation: OperationAffichage, val soldeApres: BigDecimal
)