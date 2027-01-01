package org.famille.finances.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.famille.finances.metier.dto.Compte
import org.famille.finances.metier.dto.OperationAffichage
import org.famille.finances.metier.dto.Perequation
import org.famille.finances.metier.dto.ResultatDeltaAnnuel
import org.famille.finances.metier.dto.VirementAffichage
import org.famille.finances.metier.outils.GestionEuros
import org.famille.finances.metier.proxy.MetierInterface
import org.famille.finances.ui.model.CompteResumeUi
import org.famille.finances.ui.model.ComptesScreenState
import org.famille.finances.ui.model.FeuilleCompte
import org.famille.finances.ui.navigation.UiState
import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth
import java.util.concurrent.ExecutorService

class ComptesViewModel(
    private val metierProvider: () -> MetierInterface, private val dbExecutor: ExecutorService,
    private val calculerSolde: (MetierInterface, Compte, LocalDate) -> BigDecimal,
    private val calculerDeltaAnnuel: (MetierInterface, Compte, LocalDate) -> ResultatDeltaAnnuel?,
    private val chargerOperationsMois: (MetierInterface, Long, YearMonth) -> List<OperationAffichage>,
    private val enregistrerOperation: (MetierInterface, OperationAffichage) -> Unit,
    private val enregistrerAjustement: (MetierInterface, Perequation) -> Unit,
    private val enregistrerVirement: (MetierInterface, VirementAffichage) -> Unit,
    private val supprimerOperation: (MetierInterface, OperationAffichage) -> Unit
) : ViewModel() {

    private val dbDispatcher = dbExecutor.asCoroutineDispatcher()

    private val _state = MutableStateFlow<UiState<ComptesScreenState>>(UiState.Loading)
    val state: StateFlow<UiState<ComptesScreenState>> = _state.asStateFlow()

    private val _feuilleActive = MutableStateFlow<FeuilleCompte?>(null)
    val feuilleActive: StateFlow<FeuilleCompte?> = _feuilleActive.asStateFlow()

    private val _erreurAction = MutableStateFlow<String?>(null)
    val erreurAction: StateFlow<String?> = _erreurAction.asStateFlow()

    init {
        rafraichir()
    }

    fun changerAnnee(nouvelleAnnee: Int) {
        val current = (_state.value as? UiState.Ready)?.data
        if (current != null && current.anneeSelectionnee == nouvelleAnnee) return
        rafraichir(current?.compteSelectionneId, nouvelleAnnee)
    }

    private fun calculerDateReference(annee: Int): LocalDate {
        val aujourdHui = LocalDate.now()
        return if (annee == aujourdHui.year) aujourdHui else LocalDate.of(annee, 12, 31)
    }

    fun rafraichir(compteCibleId: Long? = null, anneeCible: Int? = null) {
        val currentData = (_state.value as? UiState.Ready)?.data
        val selectedId = compteCibleId ?: currentData?.compteSelectionneId
        val mois = currentData?.moisSelectionne ?: YearMonth.now()
        val annee = anneeCible ?: currentData?.anneeSelectionnee ?: LocalDate.now().year
        val refDate = calculerDateReference(annee)
        val dateLimiteSolde = refDate.withDayOfMonth(1).plusMonths(1)

        viewModelScope.launch {
            if (currentData == null) {
                _state.value = UiState.Loading
            }
            runCatching {
                withContext(dbDispatcher) {
                    val metier = metierProvider()
                    val comptes = metier.listerComptes()
                    val resumes = comptes.map { compte ->
                        CompteResumeUi(
                            compte = compte,
                            soldeActuel = calculerSolde(metier, compte, dateLimiteSolde),
                            deltaAnnuel = calculerDeltaAnnuel(metier, compte, refDate)
                        )
                    }
                    val actifId = selectedId?.takeIf { id -> comptes.any { it.id() == id } }
                        ?: comptes.firstOrNull()?.id()

                    val ops = if (actifId != null) {
                        chargerOperationsMois(metier, actifId, mois)
                    } else {
                        emptyList()
                    }

                    ComptesScreenState(
                        comptes = resumes, compteSelectionneId = actifId,
                        moisSelectionne = mois, anneeSelectionnee = annee,
                        soldeMois = actifId?.let { id ->
                            resumes.firstOrNull { it.compte.id() == id }?.soldeActuel
                        }, deltaMois = actifId?.let { id ->
                            resumes.firstOrNull { it.compte.id() == id }?.deltaAnnuel?.delta()
                        }, operationsMois = ops, isLoadingDetail = false
                    )
                }
            }.onSuccess { data ->
                _state.value = UiState.Ready(data)
            }.onFailure { ex ->
                _state.value = UiState.Error(ex.message ?: "Erreur de chargement")
            }
        }
    }

    fun selectionnerCompte(compteId: Long) {
        val current = (_state.value as? UiState.Ready)?.data ?: return
        chargerDetail(compteId, current.moisSelectionne)
    }

    fun changerMois(deltaMois: Long) {
        val current = (_state.value as? UiState.Ready)?.data ?: return
        val compteId = current.compteSelectionneId ?: return
        chargerDetail(compteId, current.moisSelectionne.plusMonths(deltaMois))
    }

    fun ouvrirFeuille(feuille: FeuilleCompte) {
        _erreurAction.value = null
        _feuilleActive.value = feuille
    }

    fun fermerFeuille() {
        _feuilleActive.value = null
    }

    fun consommerErreurAction() {
        _erreurAction.value = null
    }

    fun validerOperation(operation: OperationAffichage, compteRetourId: Long? = null) {
        val cibleRafraichissement =
            compteRetourId ?: (_state.value as? UiState.Ready)?.data?.compteSelectionneId
            ?: operation.idCompte()
        executerEcriture(cibleRafraichissement) { metier ->
            enregistrerOperation(metier, operation)
        }
    }

    fun validerAjustement(perequation: Perequation, compteRetourId: Long? = null) {
        val cibleRafraichissement =
            compteRetourId ?: (_state.value as? UiState.Ready)?.data?.compteSelectionneId
            ?: perequation.idCompte()
        executerEcriture(cibleRafraichissement) { metier ->
            enregistrerAjustement(metier, perequation)
        }
    }

    fun validerVirement(virement: VirementAffichage, compteRetourId: Long? = null) {
        val cibleRafraichissement =
            compteRetourId ?: (_state.value as? UiState.Ready)?.data?.compteSelectionneId
            ?: virement.operationAffichage().idCompte()
        executerEcriture(cibleRafraichissement) { metier ->
            enregistrerVirement(metier, virement)
        }
    }

    fun supprimerOperation(operation: OperationAffichage, compteRetourId: Long? = null) {
        val cibleRafraichissement =
            compteRetourId ?: (_state.value as? UiState.Ready)?.data?.compteSelectionneId
            ?: operation.idCompte()
        executerEcriture(cibleRafraichissement) { metier ->
            supprimerOperation(metier, operation)
        }
    }

    private fun executerEcriture(compteId: Long, action: (MetierInterface) -> Unit) {
        viewModelScope.launch {
            runCatching {
                withContext(dbDispatcher) {
                    action(metierProvider())
                }
            }.onSuccess {
                _feuilleActive.value = null
                rafraichir(compteId)
            }.onFailure { ex ->
                _erreurAction.value = ex.message ?: "Échec de l'enregistrement"
            }
        }
    }

    private fun chargerDetail(compteId: Long, mois: YearMonth) {
        val current = (_state.value as? UiState.Ready)?.data ?: return
        _state.value = UiState.Ready(current.copy(isLoadingDetail = true))

        viewModelScope.launch {
            runCatching {
                withContext(dbDispatcher) {
                    val metier = metierProvider()
                    val ops = chargerOperationsMois(metier, compteId, mois)
                    val compte = current.comptes.firstOrNull { it.compte.id() == compteId }?.compte
                    val soldeMois = compte?.let { calculerSolde(metier, it, mois.atEndOfMonth()) }
                        ?: GestionEuros.arrondirEuros(BigDecimal.ZERO)
                    val deltaMois = compte?.let {
                        calculerDeltaAnnuel(
                            metier, it, mois.atEndOfMonth()
                        )?.delta()
                    }
                    Triple(ops, soldeMois, deltaMois)
                }
            }.onSuccess { [ops, soldeMois, deltaMois] ->
                val latest = (_state.value as? UiState.Ready)?.data ?: return@onSuccess
                _state.value = UiState.Ready(
                    latest.copy(
                        compteSelectionneId = compteId, moisSelectionne = mois,
                        soldeMois = soldeMois, deltaMois = deltaMois, operationsMois = ops,
                        isLoadingDetail = false
                    )
                )
            }.onFailure { ex ->
                _state.value = UiState.Error(ex.message ?: "Erreur de chargement du mois")
            }
        }
    }
}