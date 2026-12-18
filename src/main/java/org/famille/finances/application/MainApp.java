package org.famille.finances.application;

import io.quarkiverse.fx.FxPostStartupEvent;
import io.quarkus.logging.Log;
import io.quarkus.runtime.Quarkus;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Separator;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.famille.finances.application.compte.CompteView;
import org.famille.finances.application.configuration.DialogueConfiguration;
import org.famille.finances.application.configuration.PreferencesFenetreJfx;
import org.famille.finances.application.nature.NatureView;
import org.famille.finances.application.projection.ProjectionsView;
import org.famille.finances.application.projection.RepartitionDepensesView;
import org.famille.finances.application.transverse.CalculatriceSoldeDialog;
import org.famille.finances.application.transverse.OutilsJfx;
import org.famille.finances.backend.ServiceSauvegardeH2;
import org.famille.finances.configuration.ConfigurationFinancesService;
import org.famille.finances.configuration.FinancesConfig;
import org.famille.finances.configuration.RedemarrageApplicationService;
import org.famille.finances.configuration.SauvegardeConfigurationService;

import java.io.File;
import java.nio.file.Path;

@ApplicationScoped
public class MainApp {
    public static final String MAIN_WINDOW = "main-window";
    static final String INLINE_CSS = """
                .toggle-button {
                    -fx-background-color: #2c3e50;
                    -fx-text-fill: #ecf0f1;
                    -fx-alignment: CENTER-LEFT;
                    -fx-padding: 10 15;
                    -fx-cursor: hand;
                }
                .toggle-button:hover {
                    -fx-background-color: #34495e;
                }
                .toggle-button:selected {
                    -fx-background-color: #1abc9c; /* Couleur active/sélectionnée */
                    -fx-font-weight: bold;
                }
            """;
    private final CompteView compteView;
    private final NatureView natureView;
    private final ProjectionsView projectionsView;
    private final ServiceSauvegardeH2 serviceSauvegardeH2;
    private final RepartitionDepensesView repartitionDepensesView;
    private final ConfigurationFinancesService configurationFinancesService;
    private final SauvegardeConfigurationService sauvegardeConfigurationService;
    private final RedemarrageApplicationService redemarrageApplicationService;
    private final FinancesConfig financesConfig;

    private CalculatriceSoldeDialog calculatriceDialog;

    public MainApp(final CompteView compteView, final NatureView natureView,
                   final ProjectionsView projectionsView,
                   final ServiceSauvegardeH2 serviceSauvegardeH2,
                   final RepartitionDepensesView repartitionDepensesView,
                   final ConfigurationFinancesService configurationFinancesService,
                   final SauvegardeConfigurationService sauvegardeConfigurationService,
                   final RedemarrageApplicationService redemarrageApplicationService,
                   final FinancesConfig financesConfig) {
        this.compteView = compteView;
        this.projectionsView = projectionsView;
        this.natureView = natureView;
        this.serviceSauvegardeH2 = serviceSauvegardeH2;
        this.repartitionDepensesView = repartitionDepensesView;
        this.configurationFinancesService = configurationFinancesService;
        this.sauvegardeConfigurationService = sauvegardeConfigurationService;
        this.redemarrageApplicationService = redemarrageApplicationService;
        this.financesConfig = financesConfig;
    }

    void onPostStartup(@Observes final FxPostStartupEvent event) {
        final Stage stage = event.getPrimaryStage();
        start(stage);
    }

    public void start(final Stage primaryStage) {
        // --- 1. Conteneur principal (Le Squelette / MainLayout) ---
        final BorderPane root = new BorderPane();

        // --- 2. Barre latérale (Menu de gauche) ---
        final VBox sidebar = new VBox(OutilsJfx.SPACING);
        sidebar.setPadding(new Insets(OutilsJfx.TOP_RIGHT_BOTTOM_LEFT));
        sidebar.setPrefWidth(
                OutilsJfx.PREF_WIDTH); // Ajuste selon tes préférences (ex: 200 à 250px)


        sidebar.getStylesheets()
                .add("data:text/css;charset=utf-8," + INLINE_CSS.replace("\n", " "));
        // 1. Groupe de navigation de la sidebar
        final ToggleGroup navGroup = new ToggleGroup();

        final ToggleButton btnNavComptes = new ToggleButton("📁 Comptes & Opérations");
        final ToggleButton btnNavNatures = new ToggleButton("📁 Natures & Opérations");
        final ToggleButton btnNavProjection = new ToggleButton("📈 Projections");
        final ToggleButton btnNavRepartition = new ToggleButton("🥧 Répartition dépenses");

        btnNavComptes.setToggleGroup(navGroup);
        btnNavNatures.setToggleGroup(navGroup);
        btnNavProjection.setToggleGroup(navGroup);
        btnNavRepartition.setToggleGroup(navGroup);

        btnNavComptes.setSelected(true); // Vue par défaut au démarrage

        final Button btnNouveauCompte = createMenuButton("➕ Gérer Compte");
        final Button btnNouveauNature = createMenuButton("➕ Gérer Nature");
        final Button btnSauvegarderComptes = createMenuButton("Sauvegarder Comptes DB");
        final Button btnRestaurerComptes = createMenuButton("Restaurer Comptes DB");
        final Button btnZipComptes = createMenuButton("Sauvegarder ZIP DB");
        final Button btnQuitter = createMenuButton("Quitter");
        final Button btnChangerConfiguration = createMenuButton("Changer Configuration");
        final Button btnCalculatrice = createMenuButton("🧮 Calculatrice (+/-)");

        btnNavComptes.setMaxWidth(Double.MAX_VALUE);
        btnNavNatures.setMaxWidth(Double.MAX_VALUE);
        btnNavProjection.setMaxWidth(Double.MAX_VALUE);
        btnNavRepartition.setMaxWidth(Double.MAX_VALUE);

        btnNouveauCompte.disableProperty().bind(btnNavComptes.selectedProperty().not());
        btnNouveauNature.disableProperty().bind(btnNavNatures.selectedProperty().not());

        sidebar.getChildren()
                .addAll(new Label("Navigation"), btnNavComptes, btnNavNatures, btnNavProjection,
                        btnNavRepartition, new Separator(), new Label("Actions"), btnNouveauCompte,
                        btnNouveauNature, btnCalculatrice, new Separator(), btnZipComptes,
                        btnSauvegarderComptes, btnRestaurerComptes, new Separator(),
                        btnChangerConfiguration, btnQuitter);
        root.setLeft(sidebar);

        // --- 3. Instanciation des différentes vues ---
        final VBox comptesVBox = compteView.afficherComptesView();
        final VBox naturesVBox = natureView.afficherNaturesView();
        final VBox projectionsVBox = projectionsView.creerProjectionsView();
        final BorderPane repartitionPane = repartitionDepensesView.creerRepartitionView();

        // Vue par défaut au démarrage de l'application
        root.setCenter(comptesVBox);

        // --- 4. Gestion des actions du menu (Basculement de vues) ---
        navGroup.selectedToggleProperty().addListener((obs, oldToggle, newToggle) -> {
            if (newToggle == null) {
                // Empêche la désélection : force le retour à l'ancien bouton
                oldToggle.setSelected(true);
                return;
            }
            if (newToggle == btnNavComptes) {
                compteView.refresh();
                root.setCenter(comptesVBox);
            } else if (newToggle == btnNavNatures) {
                natureView.refresh();
                root.setCenter(naturesVBox);
            } else if (newToggle == btnNavProjection) {
                projectionsView.refresh();
                root.setCenter(projectionsVBox); // Ton écran de graphisme
            } else if (newToggle == btnNavRepartition) {
                repartitionDepensesView.rafraichirGraphique();
                root.setCenter(repartitionPane);
            }
        });

        // Le 3ème bouton ouvre une fenêtre modale (pop-up)
        btnNouveauCompte.setOnAction(e -> compteView.gererAjoutCompte(primaryStage));
        btnNouveauNature.setOnAction(e -> natureView.gererAjoutNature(primaryStage));
        btnSauvegarderComptes.setOnAction(e -> ouvrirPopupExportSql(btnSauvegarderComptes));
        btnRestaurerComptes.setOnAction(e -> ouvrirPopupImportSql(btnRestaurerComptes));
        btnZipComptes.setOnAction(e -> ouvrirPopupExportZip(btnZipComptes));
        btnQuitter.setOnAction(e -> quitterApplication(primaryStage));
        btnChangerConfiguration.setOnAction(e -> changerConfiguration(primaryStage));
        btnCalculatrice.setOnAction(e -> ouvrirCalculatrice(primaryStage));

        // --- 5. Configuration de la fenêtre principale (Stage) ---
        final Scene scene = new Scene(root, OutilsJfx.WINDOWS_WIDTH, OutilsJfx.WINDOWS_HEIGHT);
        primaryStage.setTitle("Finances Famille");
        primaryStage.setScene(scene);

        controleTaille(primaryStage);

        primaryStage.show();
    }

    // --- Méthode utilitaire pour styliser les boutons du menu ---
    private Button createMenuButton(final String text) {
        final Button btn = new Button(text);
        btn.setMaxWidth(Double.MAX_VALUE);
        btn.setStyle(OutilsJfx.BOUTON_STYLE);
        return btn;
    }

    private void ouvrirPopupExportSql(final Button bouton) {
        final Window fenetre = bouton.getScene() != null ? bouton.getScene().getWindow() : null;

        final FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Exporter une sauvegarde SQL H2");
        fileChooser.setInitialFileName(ServiceSauvegardeH2.FICHIER_SQL_DEFAUT);
        fileChooser.getExtensionFilters()
                .add(new FileChooser.ExtensionFilter(ServiceSauvegardeH2.MESSAGE_FICHIER_SQL,
                        ServiceSauvegardeH2.EXTENSION_SQL));

        final Path dossierDefaut = configurationFinancesService.dossierSauvegardes();
        if (dossierDefaut.toFile().isDirectory()) {
            fileChooser.setInitialDirectory(dossierDefaut.toFile());
        }

        final File fichierChoisi = fileChooser.showSaveDialog(fenetre);
        if (fichierChoisi == null) {
            return;
        }

        final Path cheminFinal =
                serviceSauvegardeH2.construireCheminSql(fichierChoisi, dossierDefaut);
        bouton.setDisable(true);

        final Task<Path> tache = new Task<>() {
            @Override
            protected Path call() throws Exception {
                return serviceSauvegardeH2.exporterScriptSql(cheminFinal);
            }
        };

        tache.setOnSucceeded(e -> {
            bouton.setDisable(false);
            afficherAlert(Alert.AlertType.INFORMATION, "Sauvegarde SQL",
                    "Export terminé :\n" + tache.getValue());
        });

        tache.setOnFailed(e -> {
            bouton.setDisable(false);
            final Throwable ex = tache.getException();
            afficherAlert(Alert.AlertType.ERROR, "Erreur de sauvegarde",
                    ex != null ? ex.getMessage() : "Erreur lors de l'export SQL.");
        });

        Thread.ofVirtual().start(tache);
    }

    private void ouvrirPopupImportSql(final Button bouton) {
        final Window fenetre = bouton.getScene() != null ? bouton.getScene().getWindow() : null;

        final FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Importer une sauvegarde SQL H2");
        fileChooser.getExtensionFilters()
                .add(new FileChooser.ExtensionFilter(ServiceSauvegardeH2.MESSAGE_FICHIER_SQL,
                        ServiceSauvegardeH2.EXTENSION_SQL));

        final Path dossierDefaut = configurationFinancesService.dossierSauvegardes();
        if (dossierDefaut.toFile().isDirectory()) {
            fileChooser.setInitialDirectory(dossierDefaut.toFile());
        }

        final File fichierChoisi = fileChooser.showOpenDialog(fenetre);
        if (fichierChoisi == null) {
            return;
        }

        final Path cheminSql = fichierChoisi.toPath().toAbsolutePath().normalize();
        bouton.setDisable(true);

        final Task<Void> tache = new Task<>() {
            @Override
            protected Void call() throws Exception {
                serviceSauvegardeH2.importerScriptSql(cheminSql);
                return null;
            }
        };

        tache.setOnSucceeded(e -> {
            bouton.setDisable(false);
            afficherAlert(Alert.AlertType.INFORMATION, "Importation SQL",
                    "Script rejoué avec succès :\n" + cheminSql);
            compteView.refresh();
        });

        tache.setOnFailed(e -> {
            bouton.setDisable(false);
            final Throwable ex = tache.getException();
            afficherAlert(Alert.AlertType.ERROR, "Erreur d'importation",
                    ex != null ? ex.getMessage() : "Erreur lors de l'exécution du script SQL.");
        });

        Thread.ofVirtual().start(tache);
    }

    private void ouvrirPopupExportZip(final Button bouton) {
        final Window fenetre = bouton.getScene() != null ? bouton.getScene().getWindow() : null;

        final FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Exporter une sauvegarde ZIP H2");
        fileChooser.setInitialFileName(ServiceSauvegardeH2.SAUVEGARDE_FINANCES_ZIP);
        fileChooser.getExtensionFilters()
                .add(new FileChooser.ExtensionFilter(ServiceSauvegardeH2.ARCHIVES_ZIP_ZIP,
                        ServiceSauvegardeH2.EXTENSION_ZIP));

        final Path dossierDefaut = configurationFinancesService.dossierSauvegardes();
        if (dossierDefaut.toFile().isDirectory()) {
            fileChooser.setInitialDirectory(dossierDefaut.toFile());
        }

        final File fichierChoisi = fileChooser.showSaveDialog(fenetre);
        if (fichierChoisi == null) {
            return;
        }

        final Path cheminZip =
                serviceSauvegardeH2.construireCheminZip(fichierChoisi, dossierDefaut);
        bouton.setDisable(true);

        final Task<Path> tache = new Task<>() {
            @Override
            protected Path call() throws Exception {
                return serviceSauvegardeH2.exporterBackupZip(cheminZip);
            }
        };

        tache.setOnSucceeded(e -> {
            bouton.setDisable(false);
            afficherAlert(Alert.AlertType.INFORMATION, "Sauvegarde ZIP",
                    "Archive créée :\n" + tache.getValue());
        });

        tache.setOnFailed(e -> {
            bouton.setDisable(false);
            final Throwable ex = tache.getException();
            afficherAlert(Alert.AlertType.ERROR, "Erreur de sauvegarde ZIP",
                    ex != null ? ex.getMessage() : "Erreur lors de la création de l'archive ZIP.");
        });

        Thread.ofVirtual().start(tache);
    }

    private synchronized void quitterApplication(final Stage primaryStage) {
        if (primaryStage != null) {
            primaryStage.hide();
        }
        PreferencesFenetreJfx.sauvegarderTaille(primaryStage, MAIN_WINDOW);
        Log.debugf("Exit");
        Quarkus.asyncExit();
    }

    private void changerConfiguration(final Stage primaryStage) {
        new DialogueConfiguration(primaryStage, financesConfig, configurationFinancesService,
                sauvegardeConfigurationService, redemarrageApplicationService).showAndWait();
    }

    private void ouvrirCalculatrice(final Stage primaryStage) {
        if (calculatriceDialog == null) {
            calculatriceDialog = new CalculatriceSoldeDialog(primaryStage, null);
        }
        if (!calculatriceDialog.isShowing()) {
            calculatriceDialog.show();
        }
        calculatriceDialog.toFront();
    }

    private void controleTaille(final Stage primaryStage) {
        PreferencesFenetreJfx.restaurerTaille(primaryStage, MAIN_WINDOW);

        primaryStage.setOnCloseRequest(event -> {
            event.consume();
            PreferencesFenetreJfx.sauvegarderTaille(primaryStage, MAIN_WINDOW);
            Quarkus.asyncExit();
        });
    }

    private void afficherAlert(final Alert.AlertType type, final String titre,
                               final String message) {
        Platform.runLater(() -> {
            final Alert alert = new Alert(type);
            alert.setTitle(titre);
            alert.setHeaderText(null);
            alert.setContentText(message);
            alert.showAndWait();
        });
    }
}
