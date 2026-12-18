package org.famille.finances.application.configuration;

import javafx.collections.FXCollections;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.Spinner;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.DirectoryChooser;
import javafx.stage.FileChooser;
import javafx.stage.Modality;
import javafx.stage.Stage;
import org.famille.finances.configuration.ConfigurationFinancesService;
import org.famille.finances.configuration.FinancesConfig;
import org.famille.finances.configuration.RedemarrageApplicationService;
import org.famille.finances.configuration.SauvegardeConfigurationService;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.regex.Pattern;

import static org.famille.finances.application.transverse.OutilsJfx.SPACING;
import static org.famille.finances.application.transverse.OutilsJfx.TOP_RIGHT_BOTTOM_LEFT;
import static org.famille.finances.configuration.ConfigurationFinancesService.ANNEE_2000;
import static org.famille.finances.configuration.ConfigurationFinancesService.MAX_HISTORIQUE;
import static org.famille.finances.configuration.ConfigurationFinancesService.MAX_SAUVEGARDES_AUTO;
import static org.famille.finances.configuration.ConfigurationFinancesService.MINIMUM_ANNEE_PROJECTION;
import static org.famille.finances.configuration.ConfigurationFinancesService.MIN_ANNEES_FUTURES;
import static org.famille.finances.configuration.ConfigurationFinancesService.MIN_HISTORIQUE;
import static org.famille.finances.configuration.ConfigurationFinancesService.MIN_PROJECTION_ANNEES;
import static org.famille.finances.configuration.ConfigurationFinancesService.MIN_SAUVEGARDES_AUTO;

public class DialogueConfiguration extends Dialog<Void> {

    private static final Pattern NOM_BASE_VALIDE = Pattern.compile("[a-zA-Z0-9_-]{1,64}");

    private final Stage proprietaire;
    private final ConfigurationFinancesService configurationService;

    public DialogueConfiguration(final Stage proprietaire, final FinancesConfig config,
                                 final ConfigurationFinancesService configurationService,
                                 final SauvegardeConfigurationService sauvegardeService,
                                 final RedemarrageApplicationService redemarrageService) {
        this.proprietaire = proprietaire;
        this.configurationService = Objects.requireNonNull(configurationService);

        setTitle("Configuration & Bases de données");
        setHeaderText("Base active : " + configurationService.getNomBaseCourant());
        initModality(Modality.WINDOW_MODAL);
        if (proprietaire != null) {
            initOwner(proprietaire);
        }

        final ButtonType btnAppliquerRedemarrer =
                new ButtonType("Appliquer et redémarrer", ButtonBar.ButtonData.OK_DONE);
        getDialogPane().getButtonTypes().addAll(btnAppliquerRedemarrer, ButtonType.CANCEL);

        // --- Onglet 1 : Base & Stockage ---
        final ToggleGroup groupeBase = new ToggleGroup();
        final RadioButton rbHistorique = new RadioButton("Historique");
        rbHistorique.setToggleGroup(groupeBase);
        rbHistorique.setSelected(true);

        final RadioButton rbNouvelleBase = new RadioButton("Nouvelle base / fichier");
        rbNouvelleBase.setToggleGroup(groupeBase);

        final ComboBox<String> comboHistorique = new ComboBox<>(
                FXCollections.observableArrayList(configurationService.getHistoriqueBases()));
        comboHistorique.setValue(configurationService.getNomBaseCourant());
        comboHistorique.setMaxWidth(Double.MAX_VALUE);

        final TextField champNomBase = new TextField();
        champNomBase.setPromptText("Nom de la base (sans .mv.db)");

        final Button btnParcourirBase = new Button("Parcourir...");

        final TextField champCheminBdd = new TextField(configurationService.cheminBddSaisi());
        champCheminBdd.setPromptText("Vide = <racine>/donnees");
        final Button btnParcourirBdd = new Button("Dossier...");

        final TextField champCheminSauvegarde =
                new TextField(configurationService.cheminSauvegardeSaisi());
        champCheminSauvegarde.setPromptText("Vide = <racine>/sauvegardes");
        final Button btnParcourirSauvegarde = new Button("Dossier...");

        final Spinner<Integer> spinnerMaxBackups =
                new Spinner<>(MIN_SAUVEGARDES_AUTO, MAX_SAUVEGARDES_AUTO,
                        configurationService.getMaxBackups());
        spinnerMaxBackups.setEditable(true);

        final Spinner<Integer> spinnerMaxHistorique = new Spinner<>(MIN_HISTORIQUE, MAX_HISTORIQUE,
                configurationService.getMaxHistorique());
        spinnerMaxHistorique.setEditable(true);

        mettreAJourEtatChampsBase(rbNouvelleBase.isSelected(), comboHistorique, champNomBase,
                btnParcourirBase, champCheminBdd, btnParcourirBdd);

        handleActionBase(rbHistorique, rbNouvelleBase, comboHistorique, champNomBase,
                btnParcourirBase, champCheminBdd, btnParcourirBdd, champCheminSauvegarde,
                btnParcourirSauvegarde);

        final GridPane grilleStockage = creerGrilleFormulaire();
        grilleStockage.add(new Label("Base historique :"), 0, 0);
        grilleStockage.add(comboHistorique, 1, 0);

        grilleStockage.add(new Label("Nom / fichier base :"), 0, 1);
        grilleStockage.add(new HBox(SPACING, champNomBase, btnParcourirBase), 1, 1);

        grilleStockage.add(new Label("Chemin BDD :"), 0, 2);
        grilleStockage.add(new HBox(SPACING, champCheminBdd, btnParcourirBdd), 1, 2);

        grilleStockage.add(new Label("Chemin sauvegarde :"), 0, 3);
        grilleStockage.add(new HBox(SPACING, champCheminSauvegarde, btnParcourirSauvegarde), 1, 3);

        grilleStockage.add(new Label("Max sauvegardes auto :"), 0, 4);
        grilleStockage.add(spinnerMaxBackups, 1, 4);

        grilleStockage.add(new Label("Max historique bases :"), 0, 5);
        grilleStockage.add(spinnerMaxHistorique, 1, 5);

        final VBox ongletStockageContenu =
                new VBox(SPACING, new HBox(SPACING, rbHistorique, rbNouvelleBase), grilleStockage);
        ongletStockageContenu.setPadding(new Insets(TOP_RIGHT_BOTTOM_LEFT));
        final Tab tabStockage = new Tab("Base & Stockage", ongletStockageContenu);
        tabStockage.setClosable(false);

        // --- Onglet 2 : Graphiques ---
        final Spinner<Integer> spinnerAnneesFutures =
                new Spinner<>(MIN_ANNEES_FUTURES, 50, config.graphiques().anneesFutures());
        spinnerAnneesFutures.setEditable(true);

        final CheckBox checkExclureVirements = new CheckBox("Exclure les virements par défaut");
        checkExclureVirements.setSelected(config.graphiques().exclureVirementsDefaut());

        final Spinner<Integer> spinnerProjectionAnnees =
                new Spinner<>(MIN_PROJECTION_ANNEES, 50, config.graphiques().projectionAnnees());
        spinnerProjectionAnnees.setEditable(true);

        final Spinner<Integer> spinnerMinAnnee = new Spinner<>(ANNEE_2000, MINIMUM_ANNEE_PROJECTION,
                config.graphiques().minAnneeProjection());
        spinnerMinAnnee.setEditable(true);

        final Spinner<Integer> spinnerMaxAnnee =
                new Spinner<>(ANNEE_2000, 3000, config.graphiques().maxAnneeProjection());
        spinnerMaxAnnee.setEditable(true);

        final GridPane grilleGraphiques = creerGrilleFormulaire();
        grilleGraphiques.add(new Label("Années futures :"), 0, 0);
        grilleGraphiques.add(spinnerAnneesFutures, 1, 0);

        grilleGraphiques.add(new Label("Virements :"), 0, 1);
        grilleGraphiques.add(checkExclureVirements, 1, 1);

        grilleGraphiques.add(new Label("Projection (années) :"), 0, 2);
        grilleGraphiques.add(spinnerProjectionAnnees, 1, 2);

        grilleGraphiques.add(new Label("Année min projection :"), 0, 3);
        grilleGraphiques.add(spinnerMinAnnee, 1, 3);

        grilleGraphiques.add(new Label("Année max projection :"), 0, 4);
        grilleGraphiques.add(spinnerMaxAnnee, 1, 4);

        final VBox ongletGraphiquesContenu = new VBox(SPACING, grilleGraphiques);
        ongletGraphiquesContenu.setPadding(new Insets(TOP_RIGHT_BOTTOM_LEFT));
        final Tab tabGraphiques = new Tab("Graphiques", ongletGraphiquesContenu);
        tabGraphiques.setClosable(false);

        final TabPane tabs = new TabPane(tabStockage, tabGraphiques);
        getDialogPane().setContent(tabs);

        // --- Validation + Sauvegarde + Redémarrage ---
        final Button btnOk = (Button) getDialogPane().lookupButton(btnAppliquerRedemarrer);
        handleOkAction(proprietaire, configurationService, sauvegardeService, redemarrageService,
                btnOk, rbNouvelleBase, champNomBase, comboHistorique, spinnerMinAnnee,
                spinnerMaxAnnee, champCheminBdd, champCheminSauvegarde, spinnerMaxBackups,
                spinnerMaxHistorique, spinnerAnneesFutures, checkExclureVirements,
                spinnerProjectionAnnees);
    }

    private void mettreAJourEtatChampsBase(final boolean modeNouvelleBase,
                                           final ComboBox<String> comboHistorique,
                                           final TextField champNomBase,
                                           final Button btnParcourirBase,
                                           final TextField champCheminBdd,
                                           final Button btnParcourirBdd) {
        comboHistorique.setDisable(modeNouvelleBase);
        champNomBase.setDisable(!modeNouvelleBase);
        btnParcourirBase.setDisable(!modeNouvelleBase);
        champCheminBdd.setDisable(!modeNouvelleBase);
        btnParcourirBdd.setDisable(!modeNouvelleBase);
    }

    private void handleActionBase(final RadioButton rbHistorique, final RadioButton rbNouvelleBase,
                                  final ComboBox<String> comboHistorique,
                                  final TextField champNomBase, final Button btnParcourirBase,
                                  final TextField champCheminBdd, final Button btnParcourirBdd,
                                  final TextField champCheminSauvegarde,
                                  final Button btnParcourirSauvegarde) {
        rbHistorique.selectedProperty().addListener((obs, oldVal, selected) -> {
            if (Boolean.TRUE.equals(selected)) {
                mettreAJourEtatChampsBase(false, comboHistorique, champNomBase, btnParcourirBase,
                        champCheminBdd, btnParcourirBdd);
            }
        });

        rbNouvelleBase.selectedProperty().addListener((obs, oldVal, selected) -> {
            if (Boolean.TRUE.equals(selected)) {
                mettreAJourEtatChampsBase(true, comboHistorique, champNomBase, btnParcourirBase,
                        champCheminBdd, btnParcourirBdd);
            }
        });

        btnParcourirBase.setOnAction(e -> {
            final Path choisi = selectionnerFichierBase();
            if (choisi != null) {
                champNomBase.setText(extraireNomBaseH2(choisi));
                if (choisi.getParent() != null) {
                    champCheminBdd.setText(formaterCheminPourConfig(choisi.getParent()));
                }
            }
        });

        btnParcourirBdd.setOnAction(e -> {
            final Path dossier = selectionnerDossier(champCheminBdd.getText());
            if (dossier != null) {
                champCheminBdd.setText(formaterCheminPourConfig(dossier));
            }
        });

        btnParcourirSauvegarde.setOnAction(e -> {
            final Path dossier = selectionnerDossier(champCheminSauvegarde.getText());
            if (dossier != null) {
                champCheminSauvegarde.setText(formaterCheminPourConfig(dossier));
            }
        });
    }

    private GridPane creerGrilleFormulaire() {
        final GridPane grille = new GridPane();
        grille.setHgap(SPACING);
        grille.setVgap(SPACING);
        return grille;
    }

    private void handleOkAction(final Stage proprietaire,
                                final ConfigurationFinancesService configurationService,
                                final SauvegardeConfigurationService sauvegardeService,
                                final RedemarrageApplicationService redemarrageService,
                                final Button btnOk, final RadioButton rbNouvelleBase,
                                final TextField champNomBase,
                                final ComboBox<String> comboHistorique,
                                final Spinner<Integer> spinnerMinAnnee,
                                final Spinner<Integer> spinnerMaxAnnee,
                                final TextField champCheminBdd,
                                final TextField champCheminSauvegarde,
                                final Spinner<Integer> spinnerMaxBackups,
                                final Spinner<Integer> spinnerMaxHistorique,
                                final Spinner<Integer> spinnerAnneesFutures,
                                final CheckBox checkExclureVirements,
                                final Spinner<Integer> spinnerProjectionAnnees) {
        btnOk.addEventFilter(ActionEvent.ACTION, event -> {
            final String nomCible;
            if (rbNouvelleBase.isSelected()) {
                nomCible = champNomBase.getText() == null ? "" : champNomBase.getText().trim();
                if (!NOM_BASE_VALIDE.matcher(nomCible).matches()) {
                    afficherErreur("Nom de base invalide",
                            "Utilisez uniquement lettres, chiffres, '-' ou '_' (1 à 64 " +
                                    "caractères).");
                    event.consume();
                    return;
                }
            } else {
                nomCible = comboHistorique.getValue();
                if (nomCible == null || nomCible.isBlank()) {
                    afficherErreur("Base manquante", "Sélectionnez une base dans l'historique.");
                    event.consume();
                    return;
                }
            }

            if (spinnerMinAnnee.getValue() > spinnerMaxAnnee.getValue()) {
                afficherErreur("Plage d'années invalide",
                        "L'année minimale de projection doit être inférieure ou égale à l'année " +
                                "maximale.");
                event.consume();
                return;
            }

            backupAndRestart(proprietaire, configurationService, sauvegardeService,
                    redemarrageService, spinnerMinAnnee, spinnerMaxAnnee, champCheminBdd,
                    champCheminSauvegarde, spinnerMaxBackups, spinnerMaxHistorique,
                    spinnerAnneesFutures, checkExclureVirements, spinnerProjectionAnnees, event,
                    nomCible);
        });
    }

    private Path selectionnerFichierBase() {
        final FileChooser chooser = new FileChooser();
        chooser.setTitle("Créer ou choisir une base H2");
        final Path initial = configurationService.dossierBdd();
        if (Files.isDirectory(initial)) {
            chooser.setInitialDirectory(initial.toFile());
        }
        chooser.getExtensionFilters()
                .add(new FileChooser.ExtensionFilter("Bases H2 (*.mv.db)", "*.mv.db"));
        chooser.setInitialFileName("nouvelle_base.mv.db");
        final File f = chooser.showSaveDialog(proprietaire);
        return f == null ? null : f.toPath();
    }

    private static String extraireNomBaseH2(final Path chemin) {
        String nom = chemin.getFileName().toString();
        if (nom.endsWith(".mv.db")) {
            nom = nom.substring(0, nom.length() - ".mv.db".length());
        }
        return nom.trim();
    }

    private String formaterCheminPourConfig(final Path dossier) {
        final Path normalise = dossier.toAbsolutePath().normalize();
        final Path racine = configurationService.racineApplication().toAbsolutePath().normalize();
        if (normalise.startsWith(racine)) {
            return racine.relativize(normalise).toString().replace('\\', '/');
        }
        return normalise.toString().replace('\\', '/');
    }

    private Path selectionnerDossier(final String valeurActuelle) {
        final DirectoryChooser chooser = new DirectoryChooser();
        chooser.setTitle("Choisir un dossier");
        final Path racine = configurationService.racineApplication().toAbsolutePath().normalize();
        if (valeurActuelle != null && !valeurActuelle.isBlank()) {
            final Path candidat = racine.resolve(valeurActuelle.trim()).normalize();
            if (Files.isDirectory(candidat)) {
                chooser.setInitialDirectory(candidat.toFile());
            } else if (Files.isDirectory(racine)) {
                chooser.setInitialDirectory(racine.toFile());
            }
        } else if (Files.isDirectory(racine)) {
            chooser.setInitialDirectory(racine.toFile());
        }
        final File d = chooser.showDialog(proprietaire);
        return d == null ? null : d.toPath().toAbsolutePath().normalize();
    }

    private void afficherErreur(final String titre, final String message) {
        final Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.initOwner(proprietaire);
        alert.setTitle(titre);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    private void backupAndRestart(final Stage proprietaire,
                                  final ConfigurationFinancesService configurationService,
                                  final SauvegardeConfigurationService sauvegardeService,
                                  final RedemarrageApplicationService redemarrageService,
                                  final Spinner<Integer> spinnerMinAnnee,
                                  final Spinner<Integer> spinnerMaxAnnee,
                                  final TextField champCheminBdd,
                                  final TextField champCheminSauvegarde,
                                  final Spinner<Integer> spinnerMaxBackups,
                                  final Spinner<Integer> spinnerMaxHistorique,
                                  final Spinner<Integer> spinnerAnneesFutures,
                                  final CheckBox checkExclureVirements,
                                  final Spinner<Integer> spinnerProjectionAnnees,
                                  final ActionEvent event, final String nomCible) {
        try {
            configurationService.definirCheminBdd(champCheminBdd.getText());
            configurationService.definirCheminSauvegarde(champCheminSauvegarde.getText());

            configurationService.definirMaxBackups(spinnerMaxBackups.getValue());
            configurationService.definirMaxHistoriqueBases(spinnerMaxHistorique.getValue());

            configurationService.definirParametresGraphiques(spinnerAnneesFutures.getValue(),
                    checkExclureVirements.isSelected(), spinnerProjectionAnnees.getValue(),
                    spinnerMinAnnee.getValue(), spinnerMaxAnnee.getValue());

            configurationService.basculerVersBase(nomCible);

            Files.createDirectories(configurationService.dossierBdd());
            Files.createDirectories(configurationService.dossierSauvegardes());

            sauvegardeService.enregistrerSurchargesAutomatiquement();
            redemarrageService.redemarrerApplication(proprietaire);
        } catch (final IOException ex) {
            afficherErreur("Erreur de configuration",
                    "Impossible d'enregistrer les paramètres : " + ex.getMessage());
            event.consume();
        }
    }
}