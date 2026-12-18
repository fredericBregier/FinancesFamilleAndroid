package org.famille.finances.application.projection;

import io.quarkus.logging.Log;
import io.quarkus.runtime.Shutdown;
import jakarta.enterprise.context.ApplicationScoped;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.chart.PieChart;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.util.Duration;
import org.famille.finances.application.transverse.OutilsJfx;
import org.famille.finances.configuration.ConfigurationFinancesService;
import org.famille.finances.metier.dto.Compte;
import org.famille.finances.metier.proxy.JfxMetierInterface;
import org.famille.finances.metier.usecase.StatistiquesDepensesNatureService;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.NumberFormat;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;

import static org.famille.finances.application.transverse.OutilsJfx.PREF_WIDTH;
import static org.famille.finances.application.transverse.OutilsJfx.PREF_WIDTH_COL;

@ApplicationScoped
public class RepartitionDepensesView extends BorderPane {

    private static final Compte COMPTE_TOUS = null; // null = tous les comptes

    private final StatistiquesDepensesNatureService statistiquesService;
    private final JfxMetierInterface jfxMetierInterface;
    private final ConfigurationFinancesService configurationFinancesService;

    private final ComboBox<Integer> comboAnnee = new ComboBox<>();
    private final ComboBox<Compte> comboCompte = new ComboBox<>();
    private final ProgressIndicator indicateurChargement = new ProgressIndicator();
    private final Label labelStatut = new Label();
    private final StackPane zoneGraphique = new StackPane();
    private final ExecutorService executor = Executors.newThreadPerTaskExecutor(
            Thread.ofVirtual().name("repartition-depenses-vt-", 0).factory());
    private PieChart pieChart;
    private PieDepensesTask tacheEnCours;
    private boolean synchronisationEnCours = false;
    private boolean reconstructionEnCours = false;

    private Map<String, BigDecimal> derniersTotaux;
    private Integer derniereAnnee;
    private Compte dernierCompteFiltre;

    public RepartitionDepensesView(final StatistiquesDepensesNatureService statistiquesService,
                                   final JfxMetierInterface jfxMetierInterface,
                                   final ConfigurationFinancesService configurationFinancesService) {
        this.statistiquesService = statistiquesService;
        this.jfxMetierInterface = jfxMetierInterface;
        this.configurationFinancesService = configurationFinancesService;
    }

    public BorderPane creerRepartitionView() {
        setPadding(new Insets(OutilsJfx.TOP_RIGHT_BOTTOM_LEFT));
        setTop(construireBarreFiltres());
        setCenter(construireZoneGraphique());

        brancherSurveillanceAffichage();
        initialiserValeursParDefaut();
        brancherListeners();
        rafraichirGraphique();
        return this;
    }

    private HBox construireBarreFiltres() {
        final HBox barre = new HBox(OutilsJfx.SPACING);
        barre.setAlignment(Pos.CENTER_LEFT);
        barre.setPadding(new Insets(OutilsJfx.TOP_RIGHT_BOTTOM_LEFT));

        final List<Compte> tousLesComptes = jfxMetierInterface.listerComptes();
        final int anneeActuelle = LocalDate.now(Clock.systemDefaultZone()).getYear();
        final int anneeFin = anneeActuelle + configurationFinancesService.getAnneesFutures();
        final int anneeDebut =
                tousLesComptes.stream().map(Compte::dateDebut).map(LocalDate::getYear)
                        .min(Comparator.naturalOrder()).orElse(anneeActuelle);
        final List<Integer> anneesDisponibles =
                IntStream.rangeClosed(anneeDebut, anneeFin).boxed().toList();
        comboAnnee.setItems(FXCollections.observableArrayList(anneesDisponibles));
        comboAnnee.setPrefWidth(PREF_WIDTH_COL);

        final ObservableList<Compte> optionsComptes = FXCollections.observableArrayList();
        optionsComptes.add(COMPTE_TOUS);
        optionsComptes.addAll(tousLesComptes);
        comboCompte.setItems(optionsComptes);
        comboCompte.setPrefWidth(PREF_WIDTH);
        comboCompte.setCellFactory(lv -> celluleCompte());
        comboCompte.setButtonCell(celluleCompte());

        indicateurChargement.setMaxSize(20, 20);
        indicateurChargement.setVisible(false);

        final Region espaceur = new Region();
        HBox.setHgrow(espaceur, Priority.ALWAYS);

        barre.getChildren()
                .addAll(new Label("Année :"), comboAnnee, new Label("Compte :"), comboCompte,
                        espaceur, indicateurChargement, labelStatut);
        return barre;
    }

    private StackPane construireZoneGraphique() {
        pieChart = creerPieChart();
        zoneGraphique.getChildren().setAll(pieChart);
        return zoneGraphique;
    }

    private PieChart creerPieChart() {
        final PieChart chart = new PieChart();
        chart.setTitle("Dépenses par nature");
        chart.setAnimated(false);
        chart.setLabelsVisible(true);
        chart.setLegendVisible(true);
        chart.setClockwise(true);
        return chart;
    }

    private void brancherSurveillanceAffichage() {
        sceneProperty().addListener((obs, oldScene, newScene) -> {
            if (newScene != null && isVisible() && derniersTotaux != null) {
                reconstruirePieChartAuRetour();
            }
        });

        visibleProperty().addListener((obs, wasVisible, isNowVisible) -> {
            if (Boolean.TRUE.equals(isNowVisible) && getScene() != null && derniersTotaux != null) {
                reconstruirePieChartAuRetour();
            }
        });
    }

    private void reconstruirePieChartAuRetour() {
        if (reconstructionEnCours) {
            return;
        }
        reconstructionEnCours = true;
        Platform.runLater(() -> {
            try {
                if (getScene() == null || !isVisible() || derniersTotaux == null) {
                    return;
                }
                pieChart = creerPieChart();
                zoneGraphique.getChildren().setAll(pieChart);
                appliquerDonneesAuPieChart(derniersTotaux, derniereAnnee, dernierCompteFiltre);
            } finally {
                reconstructionEnCours = false;
            }
        });
    }

    private void initialiserValeursParDefaut() {
        synchronisationEnCours = true;
        try {
            final int anneeCourante = LocalDate.now(Clock.systemDefaultZone()).getYear();
            if (!comboAnnee.getItems().isEmpty()) {
                comboAnnee.setValue(comboAnnee.getItems().contains(anneeCourante) ? anneeCourante :
                        comboAnnee.getItems().getFirst());
            } else {
                comboAnnee.setItems(FXCollections.observableArrayList(anneeCourante));
                comboAnnee.setValue(anneeCourante);
            }

            comboCompte.setValue(COMPTE_TOUS);
        } finally {
            synchronisationEnCours = false;
        }
    }

    private void brancherListeners() {
        comboAnnee.valueProperty().addListener((obs, oldVal, newVal) -> {
            if (!synchronisationEnCours && newVal != null) {
                rafraichirGraphique();
            }
        });

        comboCompte.valueProperty().addListener((obs, oldVal, newVal) -> {
            if (!synchronisationEnCours) {
                rafraichirGraphique();
            }
        });
    }

    public void rafraichirGraphique() {
        final Integer annee = comboAnnee.getValue();
        if (annee == null) {
            return;
        }

        final Compte compteFiltre = comboCompte.getValue();

        if (tacheEnCours != null && tacheEnCours.isRunning()) {
            tacheEnCours.cancel(false);
        }

        final PieDepensesTask task = new PieDepensesTask(statistiquesService, annee, compteFiltre,
                configurationFinancesService.isExclureVirementsDefaut());
        tacheEnCours = task;

        indicateurChargement.setVisible(true);
        labelStatut.setText("Calcul en cours...");

        task.setOnSucceeded(event -> {
            if (tacheEnCours != task || task.isCancelled()) {
                return;
            }
            indicateurChargement.setVisible(false);
            labelStatut.setText("");

            derniersTotaux = task.getValue();
            derniereAnnee = annee;
            dernierCompteFiltre = compteFiltre;
            appliquerDonneesAuPieChart(derniersTotaux, annee, compteFiltre);
        });

        task.setOnFailed(event -> {
            if (tacheEnCours != task) {
                return;
            }
            indicateurChargement.setVisible(false);
            labelStatut.setText("Erreur lors du calcul.");
            final Throwable ex = task.getException();
            if (ex != null) {
                Log.errorf(ex, "Erreur détectée");
            }
        });

        task.setOnCancelled(event -> {
            if (tacheEnCours == task) {
                indicateurChargement.setVisible(false);
                labelStatut.setText("");
            }
        });

        executor.submit(task);
    }

    private void appliquerDonneesAuPieChart(final Map<String, BigDecimal> totaux, final int annee,
                                            final Compte compteFiltre) {
        final ObservableList<PieChart.Data> slices = FXCollections.observableArrayList();

        if (totaux != null) {
            totaux.entrySet().stream().filter(e -> e.getValue() != null &&
                            e.getValue().compareTo(BigDecimal.ZERO) > 0)
                    .sorted(Map.Entry.comparingByValue(Comparator.reverseOrder())).forEach(
                            e -> slices.add(new PieChart.Data(e.getKey(),
                                    e.getValue().doubleValue())));
        }

        final String libelleCompte =
                (compteFiltre == null) ? "Tous les comptes" : compteFiltre.nom();

        pieChart.setTitle("Dépenses par nature — " + annee + " (" + libelleCompte + ")");
        pieChart.setData(slices);
        installerInfobulles(slices);

        Platform.runLater(() -> {
            pieChart.applyCss();
            pieChart.layout();
        });
    }

    private void installerInfobulles(final List<PieChart.Data> slices) {
        final BigDecimal total = slices.stream().map(d -> BigDecimal.valueOf(d.getPieValue()))
                .filter(v -> v.compareTo(BigDecimal.ZERO) > 0)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        if (total.compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }

        final DecimalFormatSymbols symbolesFr = DecimalFormatSymbols.getInstance(Locale.FRANCE);
        final DecimalFormat formatMontant = new DecimalFormat("#,##0.00", symbolesFr);
        final NumberFormat formatPourcent = NumberFormat.getNumberInstance(Locale.FRANCE);
        formatPourcent.setMinimumFractionDigits(1);
        formatPourcent.setMaximumFractionDigits(1);

        for (final PieChart.Data slice : slices) {
            final BigDecimal montant = BigDecimal.valueOf(slice.getPieValue());
            final BigDecimal pourcentage = montant.multiply(BigDecimal.valueOf(100))
                    .divide(total, 1, RoundingMode.HALF_UP);

            final String texte = slice.getName() + "\nMontant : " + formatMontant.format(montant) +
                    " €\nPart : " + formatPourcent.format(pourcentage) + " %";

            final Tooltip tooltip = new Tooltip(texte);
            tooltip.setShowDelay(Duration.millis(120));

            final Node noeudActuel = slice.getNode();
            if (noeudActuel != null) {
                Tooltip.install(noeudActuel, tooltip);
            }
            slice.nodeProperty().addListener((obs, ancien, nouveau) -> {
                if (ancien != null) {
                    Tooltip.uninstall(ancien, tooltip);
                }
                if (nouveau != null) {
                    Tooltip.install(nouveau, tooltip);
                }
            });
        }
    }

    private ListCell<Compte> celluleCompte() {
        return new ListCell<>() {
            @Override
            protected void updateItem(final Compte item, final boolean empty) {
                super.updateItem(item, empty);
                if (empty) {
                    setText(null);
                } else if (item == null) {
                    setText("Tous les comptes");
                } else {
                    setText(item.nom());
                }
            }
        };
    }

    @Shutdown
    public void fermer() {
        if (tacheEnCours != null && tacheEnCours.isRunning()) {
            tacheEnCours.cancel(false);
        }
        executor.shutdownNow();
    }
}