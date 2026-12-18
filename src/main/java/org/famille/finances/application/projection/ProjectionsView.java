package org.famille.finances.application.projection;

import io.quarkus.virtual.threads.VirtualThreads;
import jakarta.enterprise.context.ApplicationScoped;
import javafx.application.Platform;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Spinner;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;
import org.famille.finances.application.transverse.OutilsJfx;
import org.famille.finances.configuration.ConfigurationFinancesService;
import org.famille.finances.metier.dto.Compte;
import org.famille.finances.metier.dto.LigneProjectionMensuelle;
import org.famille.finances.metier.dto.PointProjectionMensuel;
import org.famille.finances.metier.proxy.JfxMetierInterface;
import org.famille.finances.metier.usecase.ServiceProjection;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.Clock;
import java.time.LocalDate;
import java.time.Month;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;

import static org.famille.finances.application.transverse.OutilsJfx.FORMAT_MOIS_ANNEE;
import static org.famille.finances.application.transverse.OutilsJfx.PREF_WIDTH_COL;
import static org.famille.finances.application.transverse.OutilsJfx.PREF_WIDTH_COL_SMALL;

@ApplicationScoped
public class ProjectionsView {

    public static final double PAS_GRADUATION = 50.0;
    public static final String BACKGROUND_COLOR = "-fx-background-color: ";
    public static final String BACKGROUND_INSETS = ", white; -fx-background-insets: 0, 2;";
    private final ServiceProjection serviceProjection;
    private final JfxMetierInterface jfxMetierInterface;
    private final ExecutorService vThreads;
    private final Clock clock = Clock.systemDefaultZone();

    private final ObservableList<PointProjectionMensuel> lignesProjection =
            FXCollections.observableArrayList();
    private final ObservableList<LigneProjectionMensuelle> lignesTable =
            FXCollections.observableArrayList();
    private final Map<Long, CheckBox> casesComptes = new LinkedHashMap<>();
    private final Map<Long, String> nomsComptesParId = new LinkedHashMap<>();
    private final Map<String, String> couleurParNomCompte = new LinkedHashMap<>();

    private final ComboBox<ModePeriode> comboPeriode = new ComboBox<>();
    private final Spinner<Integer> spinnerAnnee;
    private final Spinner<Integer> spinnerNbAnnees;
    private final ToggleButton btnModeTableau = new ToggleButton("Tableau");
    private final ToggleButton btnModeGraphe = new ToggleButton("Graphe");
    private final Button btnCalculer = new Button("Actualiser la projection");
    private final Button btnToutCocher = new Button("Tout cocher");
    private final Button btnUnSeulCompte = new Button("Un seul compte");

    private final TableView<LigneProjectionMensuelle> tableView = new TableView<>();
    private final CategoryAxis axeMois = new CategoryAxis();
    private final NumberAxis axeSolde = new NumberAxis();
    private final LineChart<String, Number> lineChart = new LineChart<>(axeMois, axeSolde);
    private final VBox panneauComptes = new VBox(OutilsJfx.SPACING);
    private Long compteMisEnAvantId;

    public ProjectionsView(final ServiceProjection serviceProjection,
                           final JfxMetierInterface jfxMetierInterface,
                           final ConfigurationFinancesService configurationFinancesService,
                           @VirtualThreads final ExecutorService vThreads) {
        this.serviceProjection = serviceProjection;
        this.jfxMetierInterface = jfxMetierInterface;
        this.vThreads = vThreads;
        spinnerNbAnnees = new Spinner<>(2, configurationFinancesService.getAnneesFutures(),
                configurationFinancesService.getProjectionAnnees());
        spinnerAnnee = new Spinner<>(configurationFinancesService.getMinAnneeProjection(),
                configurationFinancesService.getMaxAnneeProjection(),
                LocalDate.now(clock).getYear() + 1);
    }

    public VBox creerProjectionsView() {
        final VBox racine = new VBox(OutilsJfx.SPACING);
        racine.setPadding(new Insets(OutilsJfx.TOP_RIGHT_BOTTOM_LEFT));

        final Label titre = new Label("Vue : Projections mensuelles (solde au 1er du mois)");
        titre.setStyle(OutilsJfx.FX_FONT_STYLE_TITLE);

        configurerControles();
        configurerTableView();
        configurerLineChart();

        final VBox barreFiltres = creerBarreFiltres();
        final ScrollPane scrollComptes = new ScrollPane(panneauComptes);
        scrollComptes.setPrefHeight(OutilsJfx.PREF_HEIGHT);
        scrollComptes.setFitToWidth(true);

        final StackPane zoneAffichage = new StackPane(tableView, lineChart);
        VBox.setVgrow(zoneAffichage, Priority.ALWAYS);

        appliquerModeAffichage(btnModeTableau.isSelected());
        chargerListeComptes();

        racine.getChildren().addAll(titre, barreFiltres, scrollComptes, zoneAffichage);
        return racine;
    }

    public void refresh() {
        chargerListeComptes();
        lancerCalculProjection();
    }

    private void configurerControles() {
        final int anneeCourante = LocalDate.now(clock).getYear();
        spinnerAnnee.getValueFactory().setValue(anneeCourante + 1);

        comboPeriode.getItems().setAll(ModePeriode.values());
        comboPeriode.setValue(ModePeriode.FIN_ANNEE_COURANTE);

        spinnerAnnee.setDisable(true);
        spinnerNbAnnees.setDisable(true);
        comboPeriode.valueProperty().addListener((obs, oldVal, newVal) -> {
            spinnerAnnee.setDisable(newVal != ModePeriode.ANNEE_FUTURE);
            spinnerNbAnnees.setDisable(newVal != ModePeriode.PLURIANNUEL);
        });

        final ToggleGroup groupeMode = new ToggleGroup();
        btnModeTableau.setMinWidth(Region.USE_PREF_SIZE);
        btnModeGraphe.setMinWidth(Region.USE_PREF_SIZE);
        btnCalculer.setMinWidth(Region.USE_PREF_SIZE);
        btnModeTableau.setToggleGroup(groupeMode);
        btnModeGraphe.setToggleGroup(groupeMode);
        btnModeTableau.setSelected(true);

        groupeMode.selectedToggleProperty().addListener((obs, oldT, newT) -> {
            if (newT == null && oldT != null) {
                oldT.setSelected(true);
                return;
            }
            appliquerModeAffichage(newT == btnModeTableau);
        });

        btnCalculer.setOnAction(e -> lancerCalculProjection());

        btnToutCocher.setOnAction(e -> {
            casesComptes.values().forEach(cb -> cb.setSelected(true));
            lancerCalculProjection();
        });

        btnUnSeulCompte.setOnAction(e -> selectionnerUnSeulCompte());
    }

    private VBox creerBarreFiltres() {
        final HBox lignePeriode = new HBox(OutilsJfx.SPACING);
        lignePeriode.setAlignment(Pos.CENTER_LEFT);
        lignePeriode.getChildren()
                .addAll(new Label("Période :"), comboPeriode, new Label("Année :"), spinnerAnnee,
                        new Label("Nb années :"), spinnerNbAnnees);

        final HBox ligneActions = new HBox(OutilsJfx.SPACING);
        ligneActions.setAlignment(Pos.CENTER_LEFT);
        ligneActions.getChildren()
                .addAll(new Label("Affichage :"), btnModeTableau, btnModeGraphe, btnCalculer);

        final VBox barre = new VBox(OutilsJfx.SPACING);
        barre.getChildren().addAll(lignePeriode, ligneActions);
        return barre;
    }

    private void appliquerModeAffichage(final boolean modeTableau) {
        tableView.setVisible(modeTableau);
        tableView.setManaged(modeTableau);
        lineChart.setVisible(!modeTableau);
        lineChart.setManaged(!modeTableau);
    }

    private void configurerTableView() {
        tableView.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        tableView.setPlaceholder(new Label("Aucune projection à afficher."));
        tableView.setItems(lignesTable);
        reconstruireColonnesTable(List.of());
    }

    private void configurerLineChart() {
        axeMois.setLabel("Mois");
        axeSolde.setLabel("Solde au 1er (€)");
        axeSolde.setForceZeroInRange(false);
        lineChart.setTitle("Évolution mensuelle des soldes");
        lineChart.setCreateSymbols(true);
        lineChart.setAnimated(false);

        final NumberFormat formatMontant = OutilsJfx.decimalFormat();
        axeSolde.setTickLabelFormatter(new StringConverter<>() {
            @Override
            public String toString(final Number object) {
                if (object == null) {
                    return "";
                }
                return formatMontant.format(object.doubleValue());
            }

            @Override
            public Number fromString(final String string) {
                return null;
            }
        });
    }

    private void chargerListeComptes() {
        final Set<Long> anciensCoches = getComptesSelectionnes();
        panneauComptes.getChildren().clear();
        casesComptes.clear();
        nomsComptesParId.clear();

        final HBox barreRaccourcis = new HBox(OutilsJfx.SPACING);
        barreRaccourcis.setAlignment(Pos.CENTER_LEFT);
        barreRaccourcis.getChildren()
                .addAll(new Label("Comptes :"), btnToutCocher, btnUnSeulCompte);

        final HBox ligneCases = new HBox(OutilsJfx.SPACING);
        ligneCases.setAlignment(Pos.CENTER_LEFT);

        final List<Compte> comptes = jfxMetierInterface.listerComptes();
        for (final Compte compte : comptes) {
            nomsComptesParId.put(compte.id(), compte.nom());
            final String couleurHex = PaletteCompte.couleurHexPourCompte(compte.id());
            couleurParNomCompte.putIfAbsent(compte.nom(), couleurHex);
            final CheckBox cb = new CheckBox(compte.nom());
            cb.setSelected(anciensCoches.isEmpty() || anciensCoches.contains(compte.id()));
            casesComptes.put(compte.id(), cb);
            ligneCases.getChildren().add(cb);
        }

        panneauComptes.getChildren().addAll(barreRaccourcis, ligneCases);
    }

    private void selectionnerUnSeulCompte() {
        if (casesComptes.isEmpty()) {
            return;
        }
        Long compteCibleId = null;
        for (final var entry : casesComptes.entrySet()) {
            if (entry.getValue().isSelected()) {
                compteCibleId = entry.getKey();
                break;
            }
        }
        if (compteCibleId == null) {
            compteCibleId = casesComptes.keySet().iterator().next();
        }

        for (final var entry : casesComptes.entrySet()) {
            entry.getValue().setSelected(entry.getKey().equals(compteCibleId));
        }
        lancerCalculProjection();
    }

    private Set<Long> getComptesSelectionnes() {
        final Set<Long> ids = new LinkedHashSet<>();
        casesComptes.forEach((id, cb) -> {
            if (cb.isSelected()) {
                ids.add(id);
            }
        });

        return ids;
    }

    private List<CompteColonne> getComptesSelectionnesOrdonnes(final Set<Long> comptesIds) {
        final List<CompteColonne> selection = new ArrayList<>(comptesIds.size());
        for (final Long id : comptesIds) {
            final String nom = nomsComptesParId.getOrDefault(id, "Compte #" + id);
            selection.add(new CompteColonne(id, nom));
        }
        return selection;
    }

    private YearMonth[] calculerBornesMois() {
        final YearMonth moisCourant = YearMonth.now(clock);
        return switch (comboPeriode.getValue()) {
            case FIN_ANNEE_COURANTE -> new YearMonth[]{moisCourant,
                    YearMonth.of(moisCourant.getYear(), Month.DECEMBER)};
            case ANNEE_FUTURE -> {
                final int annee = spinnerAnnee.getValue();
                yield new YearMonth[]{YearMonth.of(annee, Month.JANUARY),
                        YearMonth.of(annee, Month.DECEMBER)};
            }
            case PLURIANNUEL -> {
                final int nbAnnees = spinnerNbAnnees.getValue();
                yield new YearMonth[]{moisCourant, moisCourant.plusYears(nbAnnees).minusMonths(1)};
            }
        };
    }

    private void lancerCalculProjection() {
        final Set<Long> comptesIds = getComptesSelectionnes();
        if (comptesIds.isEmpty()) {
            lignesProjection.clear();
            lignesTable.clear();
            reconstruireColonnesTable(List.of());
            mettreAJourGraphe(List.of());
            return;
        }

        final List<CompteColonne> comptesOrdonnes = getComptesSelectionnesOrdonnes(comptesIds);
        final List<Long> comptesIdsOrdonnes =
                comptesOrdonnes.stream().map(CompteColonne::id).toList();

        final YearMonth[] bornes = calculerBornesMois();
        final YearMonth moisDebut = bornes[0];
        final YearMonth moisFin = bornes[1];

        btnCalculer.setDisable(true);
        final Task<List<PointProjectionMensuel>> task = new Task<>() {
            @Override
            protected List<PointProjectionMensuel> call() {
                return serviceProjection.projeterSoldesDebutMois(comptesIds, moisDebut, moisFin);
            }
        };

        task.setOnSucceeded(e -> {
            btnCalculer.setDisable(false);
            final List<PointProjectionMensuel> points =
                    serviceProjection.trierPoints(task.getValue());
            lignesProjection.setAll(points);
            reconstruireColonnesTable(comptesOrdonnes);
            lignesTable.setAll(
                    serviceProjection.construireLignesCroisees(points, comptesIdsOrdonnes));
            mettreAJourGraphe(points);
        });

        task.setOnFailed(e -> {
            btnCalculer.setDisable(false);
            final Throwable ex = task.getException();
            final Alert alert = new Alert(Alert.AlertType.ERROR);
            alert.setTitle("Erreur de projection");
            alert.setHeaderText(null);
            alert.setContentText(ex != null ? ex.getMessage() : "Erreur lors du calcul.");
            alert.showAndWait();
        });

        vThreads.submit(task);
    }

    private void mettreAJourGraphe(final List<PointProjectionMensuel> points) {
        compteMisEnAvantId = null;
        lineChart.getData().clear();
        axeMois.getCategories().clear();
        if (points.isEmpty()) {
            axeSolde.setAutoRanging(true);
            axeSolde.setForceZeroInRange(true);
            return;
        }

        ajusterEchelleSolde(points);

        final Map<Long, XYChart.Series<String, Number>> seriesParCompte = new LinkedHashMap<>();
        for (final PointProjectionMensuel pt : points) {
            final String libelleMois = pt.mois().format(FORMAT_MOIS_ANNEE);
            final XYChart.Series<String, Number> serie =
                    seriesParCompte.computeIfAbsent(pt.compteId(), id -> {
                        final XYChart.Series<String, Number> s = new XYChart.Series<>();
                        s.setName(pt.nomCompte());
                        return s;
                    });

            final XYChart.Data<String, Number> point =
                    new XYChart.Data<>(libelleMois, pt.soldeDebutMois());
            final String texteTooltip = pt.nomCompte() + " — " + libelleMois + " : " +
                    OutilsJfx.decimalFormat().format(pt.soldeDebutMois());

            point.nodeProperty().addListener((obs, oldNode, newNode) -> {
                if (newNode != null) {
                    Tooltip.install(newNode, new Tooltip(texteTooltip));
                }
            });

            serie.getData().add(point);
        }

        lineChart.getData().addAll(seriesParCompte.values());

        Platform.runLater(() -> {
            lineChart.applyCss();
            lineChart.layout();
            synchroniserLegende(seriesParCompte, couleurParNomCompte);
            appliquerMiseEnAvant();
            seriesParCompte.forEach((compteId, serie) -> {
                final String couleur = PaletteCompte.couleurHexPourCompte(compteId);
                final Node ligne = serie.getNode();
                if (ligne != null) {
                    final String epaisseur =
                            compteId.equals(compteMisEnAvantId) ? "3.5px" : "2.2px";
                    ligne.setStyle(
                            "-fx-stroke: " + couleur + "; -fx-stroke-width: " + epaisseur + ";");
                }
                for (final XYChart.Data<String, Number> d : serie.getData()) {
                    if (d.getNode() != null) {
                        d.getNode().setStyle(BACKGROUND_COLOR + couleur + BACKGROUND_INSETS);
                    }
                    d.nodeProperty().addListener((obs, oldN, newN) -> {
                        if (newN != null) {
                            newN.setStyle(BACKGROUND_COLOR + couleur + BACKGROUND_INSETS);
                        }
                    });
                }
            });
        });
    }

    private void ajusterEchelleSolde(final List<PointProjectionMensuel> points) {
        BigDecimal minVal = points.getFirst().soldeDebutMois();
        BigDecimal maxVal = points.getFirst().soldeDebutMois();
        for (final PointProjectionMensuel pt : points) {
            final BigDecimal val = pt.soldeDebutMois();
            if (minVal == null || val.compareTo(minVal) < 0) {
                minVal = val;
            }
            if (maxVal == null || val.compareTo(maxVal) > 0) {
                maxVal = val;
            }
        }

        final double minDouble = minVal.doubleValue();
        final double maxDouble = maxVal.doubleValue();
        final double amplitude = Math.max(maxDouble - minDouble, 100.0);
        final double marge = amplitude * 0.10;

        final double borneMin = Math.floor((minDouble - marge) / 100.0) * 100.0;
        final double borneMax = Math.ceil((maxDouble + marge) / 100.0) * 100.0;

        axeSolde.setForceZeroInRange(false);
        axeSolde.setAutoRanging(false);
        axeSolde.setLowerBound(borneMin);
        axeSolde.setUpperBound(borneMax);
        axeSolde.setTickUnit(calculerPasGraduation(borneMax - borneMin));
    }

    private double calculerPasGraduation(final double etendue) {
        final double pasBrut = etendue / 8.0;
        if (pasBrut <= PAS_GRADUATION) {
            return PAS_GRADUATION;
        }
        final double ordre = Math.pow(10.0, Math.floor(Math.log10(pasBrut)));
        return Math.ceil(pasBrut / ordre) * ordre;
    }

    private void synchroniserLegende(
            final Map<Long, XYChart.Series<String, Number>> seriesParCompte,
            final Map<String, String> couleurParNomCompte) {
        final Map<String, Long> compteIdParNom = new LinkedHashMap<>();
        for (final var entry : seriesParCompte.entrySet()) {
            compteIdParNom.putIfAbsent(entry.getValue().getName(), entry.getKey());
        }

        for (final Node node : lineChart.lookupAll(".chart-legend-item")) {
            if (node instanceof final Label itemLabel) {
                final String nomCompte = itemLabel.getText();
                final String couleurHex = couleurParNomCompte.get(nomCompte);
                if (couleurHex != null && itemLabel.getGraphic() != null) {
                    itemLabel.getGraphic()
                            .setStyle(BACKGROUND_COLOR + couleurHex + BACKGROUND_INSETS);
                }

                final Long compteId = compteIdParNom.get(nomCompte);
                if (compteId != null) {
                    itemLabel.setCursor(javafx.scene.Cursor.HAND);
                    itemLabel.setOnMouseClicked(event -> {
                        if (compteId.equals(compteMisEnAvantId)) {
                            compteMisEnAvantId = null;
                        } else {
                            compteMisEnAvantId = compteId;
                        }
                        appliquerMiseEnAvant();
                    });
                }
            }
        }
    }

    private void appliquerMiseEnAvant() {
        for (final XYChart.Series<String, Number> serie : lineChart.getData()) {
            miseEnAvantSerie(serie);
        }
    }

    private void miseEnAvantSerie(final XYChart.Series<String, Number> serie) {
        final Long compteId = trouverCompteIdPourSerie(serie);
        final String couleurHex = PaletteCompte.couleurHexPourCompte(compteId);
        final boolean aucunFiltre = compteMisEnAvantId == null;
        final boolean estSelectionne = compteId != null && compteId.equals(compteMisEnAvantId);

        final Node ligne = serie.getNode();
        if (ligne != null) {
            final String epaisseur = estSelectionne ? "3.5px" : "2.2px";
            final double opacite = (aucunFiltre || estSelectionne) ? 1.0 : 0.25;
            ligne.setStyle("-fx-stroke: " + couleurHex + "; -fx-stroke-width: " + epaisseur +
                    "; -fx-opacity: " + opacite + ";");
        }

        for (final XYChart.Data<String, Number> point : serie.getData()) {
            if (point.getNode() != null) {
                final double opacitePoint = (aucunFiltre || estSelectionne) ? 1.0 : 0.25;
                point.getNode().setStyle(BACKGROUND_COLOR + couleurHex +
                        ", white; -fx-background-insets: 0, 2; -fx-opacity: " + opacitePoint + ";");
            }
        }
    }

    private Long trouverCompteIdPourSerie(final XYChart.Series<String, Number> serie) {
        for (final PointProjectionMensuel pt : lignesProjection) {
            if (pt.nomCompte().equals(serie.getName())) {
                return pt.compteId();
            }
        }
        return null;
    }

    private void reconstruireColonnesTable(final List<CompteColonne> comptesSelectionnes) {
        tableView.getColumns().clear();
        final List<TableColumn<LigneProjectionMensuelle, ?>> colonnes = new ArrayList<>();

        // 1. Colonne Date (mois/année)
        final TableColumn<LigneProjectionMensuelle, String> colDate = new TableColumn<>("Date");
        colDate.setPrefWidth(PREF_WIDTH_COL_SMALL);
        colDate.setCellValueFactory(cell -> new ReadOnlyStringWrapper(
                cell.getValue().mois().format(FORMAT_MOIS_ANNEE)));
        colonnes.add(colDate);

        // 2. Une colonne par compte sélectionné (avec couleur PaletteCompte)
        for (final CompteColonne compte : comptesSelectionnes) {
            final String couleurHex = PaletteCompte.couleurHexPourCompte(compte.id());

            final TableColumn<LigneProjectionMensuelle, BigDecimal> colCompte =
                    new TableColumn<>(compte.nom());
            colCompte.setPrefWidth(PREF_WIDTH_COL);
            colCompte.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(
                    cell.getValue().soldePourCompte(compte.id())));
            colCompte.setCellFactory(col -> creerCelluleMontant(couleurHex, false));
            colonnes.add(colCompte);
        }

        // 3. Colonne Solde global (somme)
        final TableColumn<LigneProjectionMensuelle, BigDecimal> colGlobal =
                new TableColumn<>("Solde global");
        colGlobal.setPrefWidth(PREF_WIDTH_COL);
        colGlobal.setMaxWidth(Double.MAX_VALUE);
        colGlobal.setCellValueFactory(
                cell -> new ReadOnlyObjectWrapper<>(cell.getValue().soldeGlobal()));
        colGlobal.setCellFactory(col -> creerCelluleMontant("#111111", true));
        colonnes.add(colGlobal);

        tableView.getColumns().setAll(colonnes);
    }

    private TableCell<LigneProjectionMensuelle, BigDecimal> creerCelluleMontant(
            final String couleurHex, final boolean gras) {
        return new TableCell<>() {
            @Override
            protected void updateItem(final BigDecimal montant, final boolean empty) {
                super.updateItem(montant, empty);
                if (empty || montant == null) {
                    setText(null);
                    setStyle("");
                    return;
                }
                setText(OutilsJfx.decimalFormat().format(montant));
                setAlignment(Pos.CENTER_RIGHT);
                final String poids = gras ? "-fx-font-weight: bold;" : "";
                setStyle("-fx-text-fill: " + couleurHex + "; " + poids);
            }
        };
    }
}