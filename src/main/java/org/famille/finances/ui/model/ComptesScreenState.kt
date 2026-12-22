package org.famille.finances.ui.model

import org.famille.finances.metier.dto.OperationAffichage
import java.math.BigDecimal
import java.time.YearMonth

data class ComptesScreenState(
    val comptes: List<CompteResumeUi> = emptyList(), val compteSelectionneId: Long? = null,
    val moisSelectionne: YearMonth = YearMonth.now(), val soldeMois: BigDecimal? = null,
    val deltaMois: BigDecimal? = null, val operationsMois: List<OperationAffichage> = emptyList(),
    val isLoadingDetail: Boolean = false
)