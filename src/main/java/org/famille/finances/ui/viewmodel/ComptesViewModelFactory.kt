package org.famille.finances.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import org.famille.finances.metier.dto.Compte
import org.famille.finances.metier.dto.OperationAffichage
import org.famille.finances.metier.dto.Perequation
import org.famille.finances.metier.dto.ResultatDeltaAnnuel
import org.famille.finances.metier.dto.VirementAffichage
import org.famille.finances.metier.proxy.MetierInterface
import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth
import java.util.concurrent.ExecutorService

class ComptesViewModelFactory(
    private val metierProvider: () -> MetierInterface, private val dbExecutor: ExecutorService,
    private val calculerSolde: (MetierInterface, Compte, LocalDate) -> BigDecimal,
    private val calculerDeltaAnnuel: (MetierInterface, Compte, LocalDate) -> ResultatDeltaAnnuel?,
    private val chargerOperationsMois: (MetierInterface, Long, YearMonth) -> List<OperationAffichage>,
    private val enregistrerOperation: (MetierInterface, OperationAffichage) -> Unit,
    private val enregistrerAjustement: (MetierInterface, Perequation) -> Unit,
    private val enregistrerVirement: (MetierInterface, VirementAffichage) -> Unit,
    private val supprimerOperation: (MetierInterface, OperationAffichage) -> Unit
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        require(modelClass.isAssignableFrom(ComptesViewModel::class.java)) {
            "ViewModel inconnu : ${modelClass.name}"
        }
        return ComptesViewModel(
            metierProvider = metierProvider, dbExecutor = dbExecutor, calculerSolde = calculerSolde,
            calculerDeltaAnnuel = calculerDeltaAnnuel,
            chargerOperationsMois = chargerOperationsMois,
            enregistrerOperation = enregistrerOperation,
            enregistrerAjustement = enregistrerAjustement,
            enregistrerVirement = enregistrerVirement, supprimerOperation = supprimerOperation
        ) as T
    }
}