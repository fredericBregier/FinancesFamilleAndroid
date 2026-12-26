package org.famille.finances.ui

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import org.famille.finances.backend.AndroidJsonBackupManager
import org.famille.finances.backend.AndroidJsonSync
import org.famille.finances.backend.ExportJsonAndroid
import org.famille.finances.backend.FinancesContainer
import org.famille.finances.backend.ImportJson
import org.famille.finances.configuration.ConfigurationFinancesService
import org.famille.finances.metier.dto.ResultatDeltaAnnuel
import org.famille.finances.metier.dto.TypeTransaction
import org.famille.finances.ui.components.AProposDialog
import org.famille.finances.ui.components.ConfigurationDialog
import org.famille.finances.ui.components.JsonSyncCard
import org.famille.finances.ui.components.lireAppInfo
import org.famille.finances.ui.navigation.FinanceTab
import org.famille.finances.ui.navigation.FinancesNavHost
import org.famille.finances.ui.viewmodel.ComptesViewModelFactory
import java.io.InputStream
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class MainActivity : ComponentActivity() {

    private val dbExecutor: ExecutorService = Executors.newSingleThreadExecutor()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val container = runCatching { FinancesContainer.getInstance() }.getOrNull()
        val comptesFactory: ComptesViewModelFactory? = container?.let { c ->
            val calculParMois = c.calculParMois()
            val calculDelta = c.calculDeltaAjustement()
            val virementService = c.virementService()

            ComptesViewModelFactory(
                metierProvider = { c.metierInterface() },
                dbExecutor = dbExecutor, calculerSolde = { _, compte, date ->
                    calculParMois.dernierPerequation(date, compte.id()).montantReel()
                }, calculerDeltaAnnuel = { _, compte, date ->
                    val resume = calculDelta.calculerResumeAnnuelCompte(compte.id(), date)
                    ResultatDeltaAnnuel(
                        resume.compteId(), resume.delta(), resume.dateReference()
                    )
                }, chargerOperationsMois = { _, compteId, mois ->
                    val premierJourMois = mois.atDay(1)
                    val perequationAvant =
                        calculParMois.dernierPerequation(premierJourMois, compteId)
                    calculParMois.genererListeOperationsMois(
                        compteId, premierJourMois, perequationAvant
                    )
                }, enregistrerOperation = { metier, op ->
                    val entity = op.transformeOperation()
                    if (entity.id() <= 0L) {
                        metier.creerOperation(entity)
                    } else {
                        metier.mettreAJourOperation(entity)
                    }
                    calculDelta.invalideDeltaCompte(entity.idCompte(), entity.debut())
                }, enregistrerAjustement = { metier, perequation ->
                    if (perequation.id() <= 0L) {
                        metier.creerPerequationOuInteret(perequation)
                    } else {
                        metier.mettreAJourPerequationOuInteret(perequation)
                    }
                    calculDelta.invalideDeltaCompte(perequation.idCompte(), perequation.date())
                }, enregistrerVirement = { _, virement ->
                    val op = virement.operationAffichage()
                    val cibleId = virement.idCompteCible()
                    if (op.id() <= 0L) {
                        virementService.creerVirement(op, cibleId)
                    } else {
                        virementService.modifierVirement(op, cibleId)
                    }
                }, supprimerOperation = { metier, op ->
                    when {
                        op.virement() != null -> virementService.supprimerVirement(op)
                        op.typeTransaction() == TypeTransaction.PEREQUATION || op.typeTransaction() == TypeTransaction.INTERET -> {
                            metier.supprimerPerequationOuInteret(op.id())
                            metier.supprimerPerequationsOuInterets(
                                op.idCompte(), op.date().plusDays(1)
                            )
                        }

                        else -> metier.supprimerOperationsRecurrentes(op)
                    }
                    calculDelta.invalideDeltaCompte(op.idCompte(), op.date())
                })
        }

        val exportJsonProvider: suspend () -> String = {
            ExportJsonAndroid.exportToJson(applicationContext)
        }

        val importJsonStream: suspend (InputStream) -> ImportJson.ImportReport = { input ->
            // 1. Snapshot de sécurité avant remplacement complet
            // 1. Snapshot de sécurité avant remplacement complet
            val currentJson =
                runCatching { ExportJsonAndroid.exportToJson(applicationContext) }.getOrNull()
            if (!currentJson.isNullOrBlank()) {
                runCatching {
                    val keepLast = container?.configurationService()?.maxBackups
                        ?: ConfigurationFinancesService.DEFAUT_SAUVEGARDES_AUTO
                    val backupFile = AndroidJsonBackupManager.createAutoBackup(
                        context = applicationContext, jsonPayload = currentJson, keepLast = keepLast
                    )
                    Log.i("JsonSync", "Backup auto créé : ${backupFile.name} (keepLast=$keepLast)")
                }.onFailure {
                    Log.w("JsonSync", "Impossible de créer le backup auto avant import", it)
                }
            }

            // 2. Import JSON existant
            val report = AndroidJsonSync.importFromStream(
                context = applicationContext, inputStream = input, replaceExisting = true
            )
            container?.calculDeltaAjustement()?.invaliderTousDeltas()
            Log.i(
                "JsonSync",
                "Import JSON terminé : natures=${report.naturesImported}, " + "comptes=${report.comptesImported}, " + "taux=${report.tauxImported}, " + "operations=${report.operationsImported}, " + "perequations=${report.perequationsImported}"
            )
            report
        }

        setContent {
            MaterialTheme {
                if (container != null && comptesFactory != null) {
                    FinancesMainScaffold(
                        container = container, dbExecutor = dbExecutor,
                        comptesFactory = comptesFactory, exportJsonProvider = exportJsonProvider,
                        importJsonStream = importJsonStream, onSyncCompleted = {})
                } else {
                    Text(
                        text = "ComptesViewModelFactory non initialisée dans MainActivity",
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        }
    }

    override fun onDestroy() {
        dbExecutor.shutdown()
        super.onDestroy()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FinancesMainScaffold(
    container: FinancesContainer, dbExecutor: ExecutorService,
    comptesFactory: ComptesViewModelFactory, exportJsonProvider: suspend () -> String,
    importJsonStream: suspend (InputStream) -> ImportJson.ImportReport, onSyncCompleted: () -> Unit
) {
    val context = LocalContext.current
    val appInfo = remember(context) { lireAppInfo(context) }
    var afficherAPropos by remember { mutableStateOf(false) }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val configService = remember(container) { container.configurationService() }
    var editionComptesNaturesActif by remember(configService) {
        mutableStateOf(configService.isEditionComptesNaturesActif)
    }
    var maxBackups by remember(configService) {
        mutableStateOf(configService.maxBackups)
    }
    var afficherConfig by remember { mutableStateOf(false) }
    var afficherSyncJson by remember { mutableStateOf(false) }
    var syncReloadTrigger by remember { mutableStateOf(0) }

    Scaffold(topBar = {
        TopAppBar(title = { Text("Finances Famille") }, actions = {
            IconButton(onClick = { afficherSyncJson = true }) {
                Icon(
                    imageVector = Icons.Default.Sync, contentDescription = "Synchronisation JSON"
                )
            }
            IconButton(onClick = { afficherConfig = true }) {
                Icon(
                    imageVector = Icons.Outlined.Settings, contentDescription = "Configuration"
                )
            }
            IconButton(onClick = { afficherAPropos = true }) {
                Icon(
                    imageVector = Icons.Outlined.Info, contentDescription = "À propos"
                )
            }
        })
    }, bottomBar = {
        NavigationBar {
            FinanceTab.entries.forEach { tab ->
                val selected = currentRoute == tab.route
                NavigationBarItem(selected = selected, onClick = {
                    navController.navigate(tab.route) {
                        popUpTo(navController.graph.findStartDestination().id) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                }, icon = {
                    Icon(
                        imageVector = Icons.Default.AccountBalanceWallet,
                        contentDescription = tab.label
                    )
                }, label = { Text(tab.label) })
            }
        }
    }) { innerPadding ->
        FinancesNavHost(
            navController = navController, metierProvider = { container.metierInterface() },
            dbExecutor = dbExecutor, factory = comptesFactory,
            exportJsonProvider = exportJsonProvider, importJsonStream = importJsonStream,
            onSyncCompleted = {
                syncReloadTrigger++
                onSyncCompleted()
            }, editionComptesNaturesActif = editionComptesNaturesActif,
            modifier = Modifier.padding(innerPadding)
        )
    }

    if (afficherAPropos) {
        AProposDialog(
            appInfo = appInfo, onDismiss = { afficherAPropos = false })
    }
    if (afficherSyncJson) {
        ModalBottomSheet(onDismissRequest = { afficherSyncJson = false }) {
            JsonSyncCard(
                exportJsonProvider = exportJsonProvider, importJsonStream = importJsonStream,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                onSyncCompleted = {
                    syncReloadTrigger++
                    onSyncCompleted()
                })
        }
    }
    if (afficherConfig) {
        ConfigurationDialog(
            initialEditionActif = editionComptesNaturesActif,
            initialMaxBackups = maxBackups, onSave = { nouveauEditionActif, nouveauMaxBackups ->
                configService.setEditionComptesNaturesActif(nouveauEditionActif)
                configService.setMaxBackups(nouveauMaxBackups)
                AndroidJsonBackupManager.pruneBackups(context, nouveauMaxBackups)
                editionComptesNaturesActif = nouveauEditionActif
                maxBackups = nouveauMaxBackups
                afficherConfig = false
            }, onDismiss = { afficherConfig = false }, onForcerNettoyage = {
                dbExecutor.execute {
                    container.metierInterface().forcerNettoyagePerequationsAutomatiques()
                    container.calculDeltaAjustement().invaliderTousDeltas()
                }
            })
    }
}
