package org.famille.finances.ui.navigation

import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.famille.finances.backend.FinancesContainer
import org.famille.finances.configuration.ConfigurationFinancesService
import org.famille.finances.metier.dto.Compte
import org.famille.finances.metier.dto.Nature
import org.famille.finances.metier.dto.Operation
import org.famille.finances.metier.dto.OperationAffichage
import org.famille.finances.metier.dto.Perequation
import org.famille.finances.metier.dto.TauxInteret
import org.famille.finances.metier.dto.TypeCompte
import org.famille.finances.metier.dto.TypeTransaction
import org.famille.finances.metier.outils.GestionDates
import org.famille.finances.metier.outils.GestionEuros
import org.famille.finances.metier.proxy.MetierInterface
import org.famille.finances.metier.usecase.ServiceProjection
import org.famille.finances.ui.DetailCompteUiState
import org.famille.finances.ui.DetailNatureUiState
import org.famille.finances.ui.ModeAffichageNature
import org.famille.finances.ui.ModePeriode
import org.famille.finances.ui.ProjectionsUiState
import org.famille.finances.ui.components.CompteFormDialog
import org.famille.finances.ui.components.NatureFormDialog
import org.famille.finances.ui.model.CompteResumeUi
import org.famille.finances.ui.model.FeuilleCompte
import org.famille.finances.ui.screens.ComptesRootScreen
import org.famille.finances.ui.screens.FeuilleCompteHost
import org.famille.finances.ui.screens.HistoriqueTauxLectureSheet
import org.famille.finances.ui.screens.NaturesRootScreen
import org.famille.finances.ui.screens.PretSimulatorScreen
import org.famille.finances.ui.screens.ProjectionsScreen
import org.famille.finances.ui.screens.RepartitionScreen
import org.famille.finances.ui.viewmodel.ComptesViewModel
import org.famille.finances.ui.viewmodel.ComptesViewModelFactory
import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.util.Optional
import java.util.concurrent.ExecutorService

object FinancesRoutes {
    const val COMPTES = "comptes"
    const val NATURES = "natures"
    const val COURBES = "courbes"
    const val REPARTITION = "repartition"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FinancesNavHost(
    navController: NavHostController, metierProvider: () -> MetierInterface,
    dbExecutor: ExecutorService, factory: ComptesViewModelFactory, modifier: Modifier = Modifier,
    editionComptesNaturesActif: Boolean = false
) {
    var reloadTrigger by remember { mutableIntStateOf(0) }

    NavHost(
        navController = navController, startDestination = FinancesRoutes.COMPTES,
        modifier = modifier
    ) {
        composable(FinancesRoutes.COMPTES) {
            val comptesVm: ComptesViewModel = viewModel(factory = factory)
            val mainHandler = remember { Handler(Looper.getMainLooper()) }

            val vmState by comptesVm.state.collectAsState()
            val feuilleActive by comptesVm.feuilleActive.collectAsState()
            val erreurAction by comptesVm.erreurAction.collectAsState()

            var detailOuvertId by remember { mutableStateOf<Long?>(null) }
            var dernierePerequation by remember { mutableStateOf<Perequation?>(null) }
            var natures by remember { mutableStateOf<List<Nature>>(emptyList()) }
            var fallbackComptes by remember { mutableStateOf<List<CompteResumeUi>>(emptyList()) }

            var compteTauxOuvert by remember { mutableStateOf<Compte?>(null) }
            var tauxCompteOuvert by remember { mutableStateOf<List<TauxInteret>>(emptyList()) }
            var chargementTaux by remember { mutableStateOf(false) }
            var erreurTaux by remember { mutableStateOf<String?>(null) }

            LaunchedEffect(reloadTrigger) {
                dbExecutor.execute {
                    val loadedNatures = runCatching {
                        metierProvider().listerAllNatures()
                    }.onFailure { err ->
                        Log.e("ComptesReload", "Erreur chargement natures", err)
                    }.getOrDefault(emptyList())

                    val loadedComptes = runCatching {
                        val metier = metierProvider()
                        metier.listerComptes().map { c ->
                            CompteResumeUi(
                                compte = c, soldeActuel = c.balanceInitial() ?: BigDecimal.ZERO,
                                deltaAnnuel = null
                            )
                        }
                    }.onFailure { err ->
                        Log.e("ComptesReload", "Erreur chargement comptes", err)
                    }.getOrDefault(emptyList())

                    mainHandler.post {
                        natures = loadedNatures
                        fallbackComptes = loadedComptes
                    }
                }
                comptesVm.rafraichir(detailOuvertId)
            }

            val readyData = (vmState as? UiState.Ready)?.data
            val comptesAffiches = readyData?.comptes ?: fallbackComptes
            val compteSelectionne: Compte? = detailOuvertId?.let { id ->
                comptesAffiches.firstOrNull { it.compte.id() == id }?.compte
            }

            var vueAnnuelleDetailCompte by remember { mutableStateOf(false) }
            var operationsAnnuelleDetailCompte by remember {
                mutableStateOf<List<OperationAffichage>>(
                    emptyList()
                )
            }
            var perequationJanvierDetailCompte by remember { mutableStateOf<Perequation?>(null) }

            LaunchedEffect(
                detailOuvertId, readyData?.moisSelectionne, reloadTrigger, vueAnnuelleDetailCompte
            ) {
                val id = detailOuvertId ?: return@LaunchedEffect
                val mois = readyData?.moisSelectionne ?: YearMonth.now()
                dbExecutor.execute {
                    val calcParMois = FinancesContainer.getInstance().calculParMois()
                    val pereq = runCatching {
                        calcParMois.dernierPerequation(mois.atEndOfMonth(), id)
                    }.getOrNull()
                    val annuelResult = if (vueAnnuelleDetailCompte) {
                        runCatching {
                            val annee = mois.year
                            val ops = mutableListOf<OperationAffichage>()
                            var pereqJan: Perequation? = null
                            for (m in 1..12) {
                                val ym = YearMonth.of(annee, m)
                                val start = ym.atDay(1)
                                val end = ym.atEndOfMonth()
                                val pMois = calcParMois.dernierPerequation(start, id)
                                if (m == 1) {
                                    pereqJan = pMois
                                }
                                val listeMois =
                                    calcParMois.genererListeOperationsMois(id, end, pMois)
                                for (op in listeMois) {
                                    val isSoldeDebutFictif = op.id()
                                        .toInt() == org.famille.finances.metier.usecase.CalculParMois.PEREQUATION_SOLDE_AVANT_DATE
                                    if (m > 1 && isSoldeDebutFictif) {
                                        continue
                                    }
                                    ops.add(op)
                                }
                            }
                            Pair(pereqJan, ops.toList())
                        }.getOrNull()
                    } else {
                        null
                    }
                    mainHandler.post {
                        dernierePerequation = pereq
                        if (annuelResult != null) {
                            perequationJanvierDetailCompte = annuelResult.first
                            operationsAnnuelleDetailCompte = annuelResult.second
                        } else {
                            perequationJanvierDetailCompte = null
                            operationsAnnuelleDetailCompte = emptyList()
                        }
                    }
                }
            }

            val detailState: DetailCompteUiState? =
                if (detailOuvertId != null && compteSelectionne != null) {
                    val mois = readyData?.moisSelectionne ?: YearMonth.now()
                    val resumeAnnuel = remember(detailOuvertId, mois.year, reloadTrigger) {
                        val idCompte = detailOuvertId
                        if (idCompte == null) null
                        else runCatching {
                            val calc = FinancesContainer.getInstance()?.calculDeltaAjustement()
                            val dateRef = LocalDate.of(mois.year, 12, 31)
                            calc?.calculerResumeAnnuelCompte(idCompte, dateRef)
                        }.getOrNull()
                    }
                    DetailCompteUiState(
                        compte = compteSelectionne, moisCourant = mois,
                        dernierePerequation = if (vueAnnuelleDetailCompte) {
                            perequationJanvierDetailCompte ?: dernierePerequation
                        } else {
                            dernierePerequation
                        }, operations = if (vueAnnuelleDetailCompte) {
                            operationsAnnuelleDetailCompte
                        } else {
                            readyData?.operationsMois ?: emptyList()
                        }, nomsNaturesParId = natures.associate { it.id() to it.libelle() },
                        recettesAnnuelles = resumeAnnuel?.recettes(),
                        depensesAnnuelles = resumeAnnuel?.depenses(),
                        vueAnnuelle = vueAnnuelleDetailCompte,
                        chargement = readyData?.isLoadingDetail ?: true,
                        erreur = (vmState as? UiState.Error)?.message
                    )
                } else {
                    null
                }

            val ouvrirHistoriqueTaux: (Compte) -> Unit = { compte ->
                compteTauxOuvert = compte
                tauxCompteOuvert = emptyList()
                chargementTaux = true
                dbExecutor.execute {
                    val liste = runCatching {
                        metierProvider().listerTauxPourCompte(compte.id())
                    }.getOrDefault(emptyList())
                    mainHandler.post {
                        tauxCompteOuvert = liste
                        chargementTaux = false
                    }
                }
            }

            val onOperationClick: (OperationAffichage) -> Unit =
                remember(comptesVm, dbExecutor, mainHandler) {
                    { op ->
                        when {
                            op.virement() != null -> {
                                dbExecutor.execute {
                                    val service = FinancesContainer.getInstance().virementService()
                                    val virement = runCatching {
                                        service.recupererVirement(op)
                                    }.getOrElse {
                                        runCatching { service.supprimerVirementIsole(op) }
                                        null
                                    }
                                    mainHandler.post {
                                        if (virement != null) {
                                            comptesVm.ouvrirFeuille(
                                                FeuilleCompte.VirementForm(initial = virement)
                                            )
                                        } else {
                                            comptesVm.rafraichir(detailOuvertId)
                                            reloadTrigger++
                                        }
                                    }
                                }
                            }

                            op.typeTransaction() == TypeTransaction.INTERET -> {
                                // Intérêts : toujours automatiques, non éditables manuellement
                            }

                            op.typeTransaction() == TypeTransaction.PEREQUATION -> {
                                val perequation = op.transformePerequation()
                                if (!perequation.isAutomatique) {
                                    comptesVm.ouvrirFeuille(
                                        FeuilleCompte.AjustementForm(initial = perequation)
                                    )
                                }
                            }

                            else -> {
                                comptesVm.ouvrirFeuille(FeuilleCompte.OperationForm(initial = op))
                            }
                        }
                    }
                }

            var compteEnEdition by remember { mutableStateOf<Compte?>(null) }
            var afficherCreationCompte by remember { mutableStateOf(false) }
            var erreurEditionCompte by remember { mutableStateOf<String?>(null) }

            Column(modifier = Modifier.fillMaxSize()) {
                if (detailState == null) {

                    if (editionComptesNaturesActif) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp),
                            horizontalArrangement = Arrangement.End
                        ) {
                            OutlinedButton(
                                onClick = {
                                    erreurEditionCompte = null
                                    afficherCreationCompte = true
                                }) {
                                Text("Nouveau compte")
                            }
                        }
                    }
                }

                if (vmState is UiState.Error && comptesAffiches.isEmpty()) {
                    Text(
                        text = (vmState as UiState.Error).message,
                        color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(16.dp)
                    )
                } else {
                    ComptesRootScreen(
                        comptes = comptesAffiches, detailState = detailState,
                        onSelectCompte = { id ->
                            detailOuvertId = id
                            comptesVm.selectionnerCompte(id)
                        }, onCloseDetail = {
                            detailOuvertId = null
                        }, onChangeMois = { nouveauMois ->
                            val courant = readyData?.moisSelectionne ?: YearMonth.now()
                            val delta = ChronoUnit.MONTHS.between(courant, nouveauMois)
                            if (delta != 0L) {
                                comptesVm.changerMois(delta)
                            }
                        }, onOperationClick = onOperationClick, onNouvelleOperation = {
                            comptesVm.ouvrirFeuille(FeuilleCompte.OperationForm())
                        }, onNouveauVirement = {
                            comptesVm.ouvrirFeuille(FeuilleCompte.VirementForm())
                        }, onNouvellePerequation = {
                            comptesVm.ouvrirFeuille(FeuilleCompte.AjustementForm())
                        }, onToggleVueAnnuelle = {
                            vueAnnuelleDetailCompte = !vueAnnuelleDetailCompte
                        }, onVoirTaux = ouvrirHistoriqueTaux,
                        editionActif = editionComptesNaturesActif, onEditerCompte = { compte ->
                            erreurEditionCompte = null
                            afficherCreationCompte = false
                            compteEnEdition = compte
                        },
                        anneeReference = readyData?.anneeSelectionnee ?: LocalDate.now().year,
                        onChangeAnnee = { nouvelleAnnee ->
                            comptesVm.changerAnnee(nouvelleAnnee)
                        })
                }
            }

            compteTauxOuvert?.let { compte ->
                val rechargerTaux: () -> Unit = {
                    chargementTaux = true
                    dbExecutor.execute {
                        val liste = runCatching {
                            metierProvider().listerTauxPourCompte(compte.id())
                        }.getOrDefault(emptyList())
                        mainHandler.post {
                            tauxCompteOuvert = liste
                            chargementTaux = false
                        }
                    }
                }
                HistoriqueTauxLectureSheet(
                    nomCompte = compte.nom(),
                    taux = if (chargementTaux) emptyList() else tauxCompteOuvert, onDismiss = {
                        erreurTaux = null
                        compteTauxOuvert = null
                    }, editionActif = editionComptesNaturesActif, erreurAction = erreurTaux,
                    onCreerTaux = { date, valeur ->
                        dbExecutor.execute {
                            val res = runCatching {
                                metierProvider().creerTaux(compte.id(), date, valeur)
                                val c = FinancesContainer.getInstance()
                                runCatching {
                                    metierProvider().supprimerPerequationsOuInterets(
                                        compte.id(), date
                                    )
                                }
                                c.calculDeltaAjustement().invaliderTousDeltas()
                            }
                            mainHandler.post {
                                res.fold(onSuccess = {
                                    erreurTaux = null
                                    rechargerTaux()
                                    reloadTrigger++
                                }, onFailure = { err ->
                                    erreurTaux = err.message ?: "Erreur création taux"
                                })
                            }
                        }
                    }, onModifierTaux = { idTaux, date, valeur ->
                        dbExecutor.execute {
                            val res = runCatching {
                                metierProvider().mettreAJourTaux(idTaux, date, valeur)
                                val c = FinancesContainer.getInstance()
                                runCatching {
                                    metierProvider().supprimerPerequationsOuInterets(
                                        compte.id(), date
                                    )
                                }
                                c.calculDeltaAjustement().invaliderTousDeltas()
                            }
                            mainHandler.post {
                                res.fold(onSuccess = {
                                    erreurTaux = null
                                    rechargerTaux()
                                    reloadTrigger++
                                }, onFailure = { err ->
                                    erreurTaux = err.message ?: "Erreur mise à jour taux"
                                })
                            }
                        }
                    }, onSupprimerTaux = { idTaux ->
                        dbExecutor.execute {
                            val res = runCatching {
                                metierProvider().supprimerTaux(idTaux)
                                val c = FinancesContainer.getInstance()
                                runCatching {
                                    metierProvider().supprimerPerequationsOuInterets(
                                        compte.id(), compte.dateDebut()
                                    )
                                }
                                c.calculDeltaAjustement().invaliderTousDeltas()
                            }
                            mainHandler.post {
                                res.fold(onSuccess = {
                                    erreurTaux = null
                                    rechargerTaux()
                                    reloadTrigger++
                                }, onFailure = { err ->
                                    erreurTaux = err.message ?: "Erreur suppression taux"
                                })
                            }
                        }
                    })
            }

            if (afficherCreationCompte || compteEnEdition != null) {
                val initial = compteEnEdition
                CompteFormDialog(initial = initial, erreur = erreurEditionCompte, onDismiss = {
                    afficherCreationCompte = false
                    compteEnEdition = null
                    erreurEditionCompte = null
                }, onConfirm = { compteSaisi ->
                    dbExecutor.execute {
                        val res = runCatching {
                            val metier = metierProvider()
                            if (initial == null) metier.creerCompte(compteSaisi)
                            else metier.mettreAJourCompte(compteSaisi)
                            val c = FinancesContainer.getInstance()
                            runCatching {
                                if (initial != null) {
                                    metier.supprimerPerequationsOuInterets(
                                        initial.id(), compteSaisi.dateDebut()
                                    )
                                }
                            }
                            c.calculDeltaAjustement().invaliderTousDeltas()
                        }
                        mainHandler.post {
                            res.fold(onSuccess = {
                                afficherCreationCompte = false
                                compteEnEdition = null
                                erreurEditionCompte = null
                                reloadTrigger++
                            }, onFailure = { err ->
                                erreurEditionCompte = err.message ?: "Erreur compte"
                            })
                        }
                    }
                }, onDelete = initial?.let { cible ->
                    {
                        dbExecutor.execute {
                            val res = runCatching {
                                metierProvider().supprimerCompte(cible.id())
                                val c = FinancesContainer.getInstance()
                                c.calculDeltaAjustement().invaliderTousDeltas()
                                c.statistiquesDepensesNatureService().viderCache()
                            }
                            mainHandler.post {
                                res.fold(onSuccess = {
                                    if (detailOuvertId == cible.id()) detailOuvertId = null
                                    afficherCreationCompte = false
                                    compteEnEdition = null
                                    erreurEditionCompte = null
                                    reloadTrigger++
                                }, onFailure = { err ->
                                    erreurEditionCompte = err.message ?: "Erreur suppression compte"
                                })
                            }
                        }
                    }
                })
            }

            val feuille = feuilleActive
            val compteCourantId = detailOuvertId ?: readyData?.compteSelectionneId
            if (feuille != null && compteCourantId != null) {
                val dateDefaut = (readyData?.moisSelectionne ?: YearMonth.now()).atDay(1)
                FeuilleCompteHost(
                    feuille = feuille, compteCourantId = compteCourantId,
                    dateDefaut = dateDefaut, comptes = comptesAffiches.map { it.compte },
                    natures = natures, erreurAction = erreurAction, onDismiss = {
                        comptesVm.consommerErreurAction()
                        comptesVm.fermerFeuille()
                    }, onSaveOperation = { op ->
                        comptesVm.validerOperation(op, compteRetourId = compteCourantId)
                        reloadTrigger++
                    }, onDeleteOperation = { op ->
                        comptesVm.supprimerOperation(op, compteRetourId = compteCourantId)
                        reloadTrigger++
                    }, onSaveAjustement = { p ->
                        comptesVm.validerAjustement(p, compteRetourId = compteCourantId)
                        reloadTrigger++
                    }, onDeleteAjustement = { p ->
                        comptesVm.supprimerOperation(
                            p.transformePerequation(), compteRetourId = compteCourantId
                        )
                        reloadTrigger++
                    }, onSaveVirement = { v ->
                        comptesVm.validerVirement(v, compteRetourId = compteCourantId)
                        reloadTrigger++
                    })
            }
        }

        composable(FinancesRoutes.NATURES) {
            val mainHandler = remember { Handler(Looper.getMainLooper()) }
            var natures by remember { mutableStateOf<List<Nature>>(emptyList()) }
            var comptes by remember { mutableStateOf<List<Compte>>(emptyList()) }
            var natureSelectionnee by remember { mutableStateOf<Nature?>(null) }
            var mode by remember { mutableStateOf(ModeAffichageNature.PAR_MOIS) }
            var moisCourant by remember { mutableStateOf(YearMonth.now()) }
            var opsMois by remember { mutableStateOf<List<OperationAffichage>>(emptyList()) }
            var opsGlobales by remember { mutableStateOf<List<OperationAffichage>>(emptyList()) }
            var nomsComptes by remember { mutableStateOf<Map<Long, String>>(emptyMap()) }
            var chargement by remember { mutableStateOf(false) }
            var feuilleEditionNature by remember { mutableStateOf<FeuilleCompte?>(null) }
            var erreurEditionNature by remember { mutableStateOf<String?>(null) }
            var natureReloadKey by remember { mutableIntStateOf(0) }

            LaunchedEffect(reloadTrigger, natureReloadKey) {
                dbExecutor.execute {
                    val metier = metierProvider()
                    val loadedNatures =
                        runCatching { metier.listerAllNatures() }.getOrDefault(emptyList())
                    val loadedComptes =
                        runCatching { metier.listerComptes() }.getOrDefault(emptyList())
                    mainHandler.post {
                        natures = loadedNatures
                        comptes = loadedComptes
                        nomsComptes = loadedComptes.associate { it.id() to it.nom() }
                    }
                }
            }

            LaunchedEffect(natureSelectionnee, mode, moisCourant, reloadTrigger, natureReloadKey) {
                val nat = natureSelectionnee ?: return@LaunchedEffect
                chargement = true
                dbExecutor.execute {
                    val container = FinancesContainer.getInstance()
                    val metier = metierProvider()
                    val calculParMois = container.calculParMois()
                    val comptesCourants =
                        runCatching { metier.listerComptes() }.getOrDefault(emptyList())

                    val filtreesMois = if (mode == ModeAffichageNature.PAR_MOIS) {
                        val premierJour = moisCourant.atDay(1)
                        comptesCourants.flatMap { c ->
                            val pereq = calculParMois.dernierPerequation(premierJour, c.id())
                            if (pereq != null) {
                                calculParMois.genererListeOperationsMois(c.id(), premierJour, pereq)
                                    .filter { it.idNature() == nat.id() }
                            } else {
                                emptyList()
                            }
                        }
                    } else {
                        opsMois
                    }

                    val globalesSansRepetition: List<OperationAffichage> =
                        if (mode == ModeAffichageNature.GLOBAL_SANS_REPETITION) {
                            val opsBrutes: List<OperationAffichage> = runCatching {
                                if (nat.id() <= ConfigurationFinancesService.ID_INTERETS_OPERATION) {
                                    val perequations = metier.listerPerequationsPourNature(nat.id())
                                    if (nat.id() == ConfigurationFinancesService.ID_INTERETS_OPERATION) {
                                        perequations.map { p -> p.transformeInteret() }
                                    } else {
                                        perequations.map { p -> p.transformePerequation() }
                                    }
                                } else {
                                    metier.listerOperationsPourNature(nat.id())
                                        .map { op -> op.transforme(op.debut()) }
                                }
                            }.getOrElse { emptyList() }

                            opsBrutes.filter { it.idNature() == nat.id() }
                                .associateBy { it.id() }.values.sortedByDescending {
                                    it.debut() ?: it.date()
                                }
                        } else {
                            opsGlobales
                        }

                    mainHandler.post {
                        comptes = comptesCourants
                        nomsComptes = comptesCourants.associate { it.id() to it.nom() }
                        opsMois = filtreesMois
                        opsGlobales = globalesSansRepetition
                        chargement = false
                    }
                }
            }

            val detailState = natureSelectionnee?.let { nat ->
                DetailNatureUiState(
                    nature = nat, mode = mode, moisCourant = moisCourant, operationsMois = opsMois,
                    operationsGlobales = opsGlobales, nomsComptesParId = nomsComptes,
                    chargement = chargement
                )
            }

            var natureEnEdition by remember { mutableStateOf<Nature?>(null) }
            var afficherCreationNature by remember { mutableStateOf(false) }
            var erreurCrudNature by remember { mutableStateOf<String?>(null) }

            val estNatureTechnique: (Long) -> Boolean = { id ->
                id == ConfigurationFinancesService.ID_SOLDE_OPERATION || id == ConfigurationFinancesService.ID_PEREQUATION_OPERATION || id == ConfigurationFinancesService.ID_INTERETS_OPERATION || id == ConfigurationFinancesService.ID_VIREMENT_OPERATION
            }

            NaturesRootScreen(
                natures = natures, detailState = detailState,
                onSelectNature = { nat -> natureSelectionnee = nat },
                onCloseDetail = { natureSelectionnee = null },
                onChangeMode = { nouveauMode: ModeAffichageNature -> mode = nouveauMode },
                onChangeMois = { nouveauMois: YearMonth -> moisCourant = nouveauMois },
                editionActif = editionComptesNaturesActif, onCreerNature = {
                    erreurCrudNature = null
                    afficherCreationNature = true
                }, onEditerNature = { nat ->
                    if (!estNatureTechnique(nat.id())) {
                        erreurCrudNature = null
                        afficherCreationNature = false
                        natureEnEdition = nat
                    }
                }, onOperationClick = { op ->
                    if (op.typeTransaction() != TypeTransaction.INTERET && op.typeTransaction() != TypeTransaction.PEREQUATION) {
                        erreurEditionNature = null
                        if (op.virement() != null) {
                            dbExecutor.execute {
                                val container = FinancesContainer.getInstance()
                                val virement = runCatching {
                                    container.virementService().recupererVirement(op)
                                }.getOrElse {
                                    runCatching {
                                        container.virementService().supprimerVirementIsole(op)
                                    }
                                    null
                                }
                                mainHandler.post {
                                    if (virement != null) {
                                        feuilleEditionNature =
                                            FeuilleCompte.VirementForm(initial = virement)
                                    } else {
                                        natureReloadKey++
                                        reloadTrigger++
                                    }
                                }
                            }
                        } else {
                            feuilleEditionNature = FeuilleCompte.OperationForm(initial = op)
                        }
                    }
                })

            feuilleEditionNature?.let { feuilleActive ->
                val opRef = when (feuilleActive) {
                    is FeuilleCompte.OperationForm -> feuilleActive.initial
                    is FeuilleCompte.VirementForm -> feuilleActive.initial?.operationAffichage()
                    else -> null
                }
                val compteId =
                    opRef?.idCompte()?.takeIf { it != 0L } ?: comptes.firstOrNull()?.id() ?: 0L
                val dateRef = opRef?.date() ?: moisCourant.atDay(1)

                FeuilleCompteHost(
                    feuille = feuilleActive, compteCourantId = compteId,
                    dateDefaut = dateRef, comptes = comptes, natures = natures,
                    erreurAction = erreurEditionNature, onDismiss = {
                        erreurEditionNature = null
                        feuilleEditionNature = null
                    }, onSaveOperation = { opModifiee ->
                        dbExecutor.execute {
                            val res = runCatching {
                                val metier = metierProvider()
                                val opMetier = opModifiee.transformeOperation()
                                if (opMetier.id() == 0L) {
                                    metier.creerOperation(opMetier)
                                } else {
                                    metier.mettreAJourOperation(opMetier)
                                }
                            }
                            mainHandler.post {
                                res.fold(onSuccess = {
                                    feuilleEditionNature = null
                                    erreurEditionNature = null
                                    natureReloadKey++
                                    reloadTrigger++
                                }, onFailure = { err ->
                                    erreurEditionNature =
                                        err.message ?: "Erreur lors de l'enregistrement"
                                })
                            }
                        }
                    }, onDeleteOperation = { opASupprimer ->
                        dbExecutor.execute {
                            val res = runCatching {
                                val container = FinancesContainer.getInstance()
                                if (opASupprimer.virement() != null) {
                                    container.virementService().supprimerVirement(opASupprimer)
                                } else {
                                    metierProvider().supprimerOperation(opASupprimer.id())
                                }
                            }
                            mainHandler.post {
                                res.fold(onSuccess = {
                                    feuilleEditionNature = null
                                    erreurEditionNature = null
                                    natureReloadKey++
                                    reloadTrigger++
                                }, onFailure = { err ->
                                    erreurEditionNature =
                                        err.message ?: "Erreur lors de la suppression"
                                })
                            }
                        }
                    }, onSaveAjustement = { p ->
                        dbExecutor.execute {
                            val res = runCatching {
                                val metier = metierProvider()
                                val container = FinancesContainer.getInstance()
                                if (p.id() <= 0L) {
                                    metier.creerPerequationOuInteret(p)
                                } else {
                                    metier.mettreAJourPerequationOuInteret(p)
                                }
                                container.calculDeltaAjustement()
                                    .invalideDeltaCompte(p.idCompte(), p.date())
                                container.statistiquesDepensesNatureService().viderCache()
                            }
                            mainHandler.post {
                                res.fold(onSuccess = {
                                    feuilleEditionNature = null
                                    erreurEditionNature = null
                                    natureReloadKey++
                                    reloadTrigger++
                                }, onFailure = { err ->
                                    erreurEditionNature = err.message
                                        ?: "Erreur lors de l'enregistrement de la péréquation"
                                })
                            }
                        }
                    }, onSaveVirement = { v ->
                        dbExecutor.execute {
                            val res = runCatching {
                                val container = FinancesContainer.getInstance()
                                val service = container.virementService()
                                val op = v.operationAffichage()
                                if (op.id() == 0L) {
                                    service.creerVirement(op, v.idCompteCible())
                                } else {
                                    service.modifierVirement(op, v.idCompteCible())
                                }
                                container.statistiquesDepensesNatureService().viderCache()
                            }
                            mainHandler.post {
                                res.fold(onSuccess = {
                                    feuilleEditionNature = null
                                    erreurEditionNature = null
                                    natureReloadKey++
                                    reloadTrigger++
                                }, onFailure = { err ->
                                    erreurEditionNature = err.message
                                        ?: "Erreur lors de l'enregistrement du virement"
                                })
                            }
                        }
                    })
            }
            if (afficherCreationNature || natureEnEdition != null) {
                val initial = natureEnEdition
                val estTechnique = initial != null && estNatureTechnique(initial.id())

                NatureFormDialog(
                    initial = initial,
                    erreur = if (estTechnique) "Nature technique protégée (modification/suppression impossible)." else erreurCrudNature,
                    lectureSeule = estTechnique, onDismiss = {
                        afficherCreationNature = false
                        natureEnEdition = null
                        erreurCrudNature = null
                    }, onConfirm = { libelle ->
                        if (estTechnique) return@NatureFormDialog
                        dbExecutor.execute {
                            val res = runCatching {
                                val metier = metierProvider()
                                if (initial == null) {
                                    metier.creerNature(libelle)
                                } else {
                                    metier.mettreAJourNature(initial.id(), libelle)
                                }
                                FinancesContainer.getInstance().statistiquesDepensesNatureService()
                                    .viderCache()
                            }
                            mainHandler.post {
                                res.fold(onSuccess = {
                                    afficherCreationNature = false
                                    natureEnEdition = null
                                    erreurCrudNature = null
                                    natureReloadKey++
                                    reloadTrigger++
                                }, onFailure = { err ->
                                    erreurCrudNature =
                                        err.message ?: "Erreur lors de l'enregistrement"
                                })
                            }
                        }
                    }, onDelete = if (initial != null && !estTechnique) {
                        {
                            dbExecutor.execute {
                                val res = runCatching {
                                    metierProvider().supprimerNatureEtDependances(initial.id())
                                    FinancesContainer.getInstance().calculDeltaAjustement()
                                        .invaliderTousDeltas()
                                }
                                mainHandler.post {
                                    res.fold(onSuccess = {
                                        if (natureSelectionnee?.id() == initial.id()) {
                                            natureSelectionnee = null
                                        }
                                        afficherCreationNature = false
                                        natureEnEdition = null
                                        erreurCrudNature = null
                                        natureReloadKey++
                                        reloadTrigger++
                                    }, onFailure = { err ->
                                        erreurCrudNature =
                                            err.message ?: "Erreur lors de la suppression"
                                    })
                                }
                            }
                        }
                    } else {
                        null
                    })
            }
        }

        composable(FinancesRoutes.COURBES) {
            val mainHandler = remember { Handler(Looper.getMainLooper()) }
            var projState by remember { mutableStateOf(ProjectionsUiState(chargement = true)) }
            var refreshKey by remember { mutableIntStateOf(0) }

            LaunchedEffect(
                refreshKey, projState.modePeriode, projState.modeAnnuel, projState.anneeCible,
                projState.nbAnnees, projState.comptesSelectionnes
            ) {
                dbExecutor.execute {
                    val current = projState
                    val metier = metierProvider()
                    val comptes = runCatching { metier.listerComptes() }.getOrDefault(emptyList())
                    val comptesNonEmpruntIds =
                        comptes.filter { it.type() != TypeCompte.EMPRUNT }.map { it.id() }.toSet()

                    val selectedIds =
                        if (current.comptesSelectionnes.isEmpty() && comptes.isNotEmpty()) {
                            comptesNonEmpruntIds.ifEmpty { comptes.map { it.id() }.toSet() }
                        } else {
                            current.comptesSelectionnes.intersect(comptes.map { it.id() }.toSet())
                        }

                    val debut = YearMonth.now()
                    val fin = when (current.modePeriode) {
                        ModePeriode.FIN_ANNEE_COURANTE -> YearMonth.of(debut.year, 12)
                        ModePeriode.ANNEE_FUTURE -> YearMonth.of(
                            current.anneeCible.coerceAtLeast(debut.year), 12
                        )

                        ModePeriode.PLURIANNUEL -> debut.plusYears(
                            current.nbAnnees.coerceAtLeast(1).toLong()
                        ).minusMonths(1)
                    }

                    val calcul = runCatching {
                        val container = FinancesContainer.getInstance()
                        val service = ServiceProjection(
                            container.calculParMois(), metier, container.calculDeltaAjustement()
                        )
                        val ordresIds = comptes.filter { it.id() in selectedIds }.map { it.id() }
                        val points = if (ordresIds.isEmpty()) {
                            emptyList()
                        } else {
                            val tx = runCatching { container.transactionRunner() }.getOrNull()
                            if (tx != null) {
                                tx.inTransaction {
                                    service.projeterSoldesDebutMois(ordresIds, debut, fin)
                                }
                            } else {
                                service.projeterSoldesDebutMois(ordresIds, debut, fin)
                            }
                        }
                        val passagesNeg =
                            service.detecterPassagesNegatifsMensuels(ordresIds, debut, fin)
                        if (current.modeAnnuel) {
                            val pointsAnnuels =
                                points.groupBy { it.compteId() to it.mois().year }.values.map { groupe -> groupe.maxBy { it.mois() } }
                            service.construireLignesCroiseesAnnuelles(
                                pointsAnnuels, ordresIds, passagesNeg
                            )
                        } else {
                            service.construireLignesCroisees(points, ordresIds, passagesNeg)
                        }
                    }

                    mainHandler.post {
                        projState = calcul.fold(onSuccess = { lignes ->
                            current.copy(
                                comptes = comptes, comptesSelectionnes = selectedIds,
                                lignes = lignes, chargement = false, erreur = null
                            )
                        }, onFailure = { err ->
                            current.copy(
                                comptes = comptes, comptesSelectionnes = selectedIds,
                                chargement = false,
                                erreur = err.message ?: "Erreur lors du calcul des projections"
                            )
                        })
                    }
                }
            }

            ProjectionsScreen(state = projState, onToggleCompte = { id ->
                val next = projState.comptesSelectionnes.toMutableSet().apply {
                    if (!add(id)) remove(id)
                }
                projState = projState.copy(comptesSelectionnes = next, chargement = true)
            }, onSelectAllComptes = {
                val allIds = projState.comptes.map { it.id() }.toSet()
                val next = if (projState.comptesSelectionnes == allIds) emptySet() else allIds
                projState = projState.copy(comptesSelectionnes = next, chargement = true)
            }, onSelectMode = { mode ->
                projState = projState.copy(modePeriode = mode, chargement = true)
            }, onToggleGranularite = { annuel ->
                projState = projState.copy(modeAnnuel = annuel, chargement = true)
            }, onChangeAnneeCible = { annee ->
                projState = projState.copy(anneeCible = annee, chargement = true)
            }, onChangeNbAnnees = { nb ->
                projState = projState.copy(nbAnnees = nb, chargement = true)
            }, onToggleGraphe = { afficher ->
                projState = projState.copy(afficherGraphe = afficher)
            }, onActualiser = {
                projState = projState.copy(chargement = true)
                refreshKey++
            })
        }

        composable(FinanceTab.PRET.route) {
            val scope = rememberCoroutineScope()
            var comptesExistants by remember { mutableStateOf<List<Compte>>(emptyList()) }
            LaunchedEffect(reloadTrigger) {
                comptesExistants = withContext(Dispatchers.IO) {
                    runCatching { metierProvider().listerComptes() }.getOrDefault(emptyList())
                }
            }
            PretSimulatorScreen(
                comptesExistant = comptesExistants, onCreerCompteEmprunt = { nom, resultat, _ ->
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            val nouveauCompte = Compte(
                                0L, nom, resultat.capitalEmprunte().negate(), resultat.datePret(),
                                TypeCompte.EMPRUNT, java.util.TreeMap()
                            )
                            val created = metierProvider().creerCompte(nouveauCompte)
                            if (resultat.tauxAnnuelPct().compareTo(BigDecimal.ZERO) > 0) {
                                runCatching {
                                    metierProvider().creerTaux(
                                        created.id(), resultat.datePret(), resultat.tauxAnnuelPct()
                                    )
                                }
                            }
                        }
                        reloadTrigger++
                    }
                })
        }

        composable(FinancesRoutes.REPARTITION) {
            val mainHandler = remember { Handler(Looper.getMainLooper()) }
            val anneeCourante = LocalDate.now().year
            var anneeSelectionnee by remember { mutableIntStateOf(anneeCourante) }
            var anneesDisponibles by remember {
                mutableStateOf(listOf(anneeCourante - 1, anneeCourante, anneeCourante + 1))
            }
            var comptes by remember { mutableStateOf<List<Compte>>(emptyList()) }
            var compteFiltre by remember { mutableStateOf<Compte?>(null) }
            var exclureVirements by remember { mutableStateOf(true) }
            var totauxParNature by remember { mutableStateOf<Map<String, BigDecimal>>(emptyMap()) }
            var chargement by remember { mutableStateOf(true) }
            var erreur by remember { mutableStateOf<String?>(null) }

            var natureDrillDown by remember { mutableStateOf<String?>(null) }
            var operationsDrillDown by remember { mutableStateOf<List<Operation>>(emptyList()) }
            var chargementDrillDown by remember { mutableStateOf(false) }

            LaunchedEffect(reloadTrigger, anneeSelectionnee, compteFiltre, exclureVirements) {
                chargement = true
                erreur = null
                dbExecutor.execute {
                    val metier = metierProvider()
                    val loadedComptes =
                        runCatching { metier.listerComptes() }.getOrDefault(emptyList())

                    val anneesCalculees = runCatching {
                        val years = linkedSetOf<Int>()
                        val debutRecherche = LocalDate.of(anneeCourante - 1, 1, 1)
                        val finRecherche = LocalDate.of(anneeCourante + 10, 12, 31)
                        loadedComptes.forEach { c ->
                            metier.listerPerequationsPourCompte(
                                c.id(), debutRecherche, finRecherche, Optional.empty()
                            ).forEach { p ->
                                years.add(p.date().year)
                            }
                        }
                        years.add(anneeCourante)
                        years.sorted()
                    }.getOrElse {
                        (anneeCourante - 1..anneeCourante + 10).toList()
                    }

                    val resultat = runCatching {
                        val container = FinancesContainer.getInstance()
                        val service = container.statistiquesDepensesNatureService()
                        service.calculerDepensesAnnuellesParNature(
                            anneeSelectionnee, compteFiltre, exclureVirements
                        )
                    }

                    mainHandler.post {
                        comptes = loadedComptes
                        if (anneesCalculees.isNotEmpty()) {
                            anneesDisponibles = anneesCalculees
                        }
                        resultat.fold(onSuccess = { map ->
                            totauxParNature = map
                            erreur = null
                        }, onFailure = { err ->
                            Log.e("RepartitionNav", "Erreur calcul répartition", err)
                            totauxParNature = emptyMap()
                            erreur = err.message ?: "Erreur lors du calcul de la répartition"
                        })
                        chargement = false
                    }
                }
            }

            fun ouvrirDrillDown(libelleNature: String) {
                natureDrillDown = libelleNature
                operationsDrillDown = emptyList()
                chargementDrillDown = true
                dbExecutor.execute {
                    val metier = metierProvider()
                    val natureId = runCatching {
                        metier.listerAllNatures()
                            .firstOrNull { it.libelle().equals(libelleNature, ignoreCase = true) }
                            ?.id()
                    }.getOrNull()

                    val debutAnnee = LocalDate.of(anneeSelectionnee, 1, 1)
                    val finAnnee = LocalDate.of(anneeSelectionnee, 12, 31)
                    val filtreCompteId = compteFiltre?.id()

                    val ops = if (natureId != null) {
                        runCatching {
                            metier.listerOperationsPourNature(natureId, debutAnnee, finAnnee)
                                .filter { op -> filtreCompteId == null || op.idCompte() == filtreCompteId }
                                .sortedByDescending { it.debut() }
                        }.getOrDefault(emptyList())
                    } else {
                        emptyList()
                    }

                    mainHandler.post {
                        operationsDrillDown = ops
                        chargementDrillDown = false
                    }
                }
            }

            Column(
                modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.Top
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = compteFiltre == null, onClick = { compteFiltre = null },
                        label = { Text("Tous comptes") })
                    comptes.forEach { c ->
                        FilterChip(
                            selected = compteFiltre?.id() == c.id(), onClick = { compteFiltre = c },
                            label = { Text(c.nom()) })
                    }
                }

                if (erreur != null) {
                    Text(
                        text = erreur!!, color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }

                RepartitionScreen(
                    annee = anneeSelectionnee, anneesDisponibles = anneesDisponibles,
                    totauxParNature = totauxParNature,
                    onSelectAnnee = { y -> anneeSelectionnee = y },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    exclureVirements = exclureVirements, onToggleExclureVirements = {
                        exclureVirements = !exclureVirements
                    }) { libelle -> ouvrirDrillDown(libelle) }
            }

            natureDrillDown?.let { libelle ->
                ModalBottomSheet(onDismissRequest = { natureDrillDown = null }) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = "$libelle — $anneeSelectionnee",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(Modifier.height(8.dp))
                        if (chargementDrillDown) {
                            Text("Chargement…", style = MaterialTheme.typography.bodyMedium)
                        } else if (operationsDrillDown.isEmpty()) {
                            Text(
                                "Aucune opération sur cette période.",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        } else {
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(bottom = 24.dp)
                            ) {
                                items(operationsDrillDown) { op ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(op.label().ifBlank { "Opération" })
                                            Text(
                                                text = GestionDates.formaterDate(op.debut),
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                        }
                                        Text(
                                            text = GestionEuros.formaterEuros(op.montant),
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}