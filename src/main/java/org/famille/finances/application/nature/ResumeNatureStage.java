package org.famille.finances.application.nature;

import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.util.StringConverter;
import org.famille.finances.application.operation.OperationDialog;
import org.famille.finances.application.operation.VirementDialog;
import org.famille.finances.application.perequation.PerequationDialog;
import org.famille.finances.application.transverse.AbstractDetailOperationStage;
import org.famille.finances.metier.dto.Compte;
import org.famille.finances.metier.dto.Nature;
import org.famille.finances.metier.dto.OperationAffichage;
import org.famille.finances.metier.dto.Perequation;
import org.famille.finances.metier.dto.TypeFrequence;
import org.famille.finances.metier.dto.TypeTransaction;
import org.famille.finances.metier.dto.VirementAffichage;
import org.famille.finances.metier.proxy.JfxMetierInterface;
import org.famille.finances.metier.usecase.CalculDeltaAjustement;
import org.famille.finances.metier.usecase.CalculParMois;
import org.famille.finances.metier.usecase.VirementService;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.famille.finances.application.transverse.OutilsJfx.PREF_WIDTH;
import static org.famille.finances.application.transverse.OutilsJfx.PREF_WIDTH_COL;
import static org.famille.finances.application.transverse.OutilsJfx.SPACING;
import static org.famille.finances.application.transverse.OutilsJfx.TOP_RIGHT_BOTTOM_LEFT;
import static org.famille.finances.application.transverse.OutilsJfx.WINDOWS_HEIGHT;
import static org.famille.finances.application.transverse.OutilsJfx.WINDOWS_WIDTH;

public class ResumeNatureStage extends AbstractDetailOperationStage {
    private final Map<Long, Compte> mapCompte = new HashMap<>();
    private long idNature;

    // Le constructeur reçoit directement l'ID
    public ResumeNatureStage(final List<Compte> comptes, final long idNature,
                             final List<Nature> natures,
                             final JfxMetierInterface jfxMetierInterface,
                             final CalculParMois calculParMois,
                             final CalculDeltaAjustement calculDeltaAjustement,
                             final VirementService virementService) {
        super(comptes, natures, jfxMetierInterface, calculParMois, calculDeltaAjustement,
                virementService);
        this.idNature = idNature;
        mapCompte.putAll(
                comptes.stream().collect(Collectors.toMap(Compte::id, Function.identity())));
        setTitle("Détails par Nature");
        // 1. Utilisation d'un BorderPane comme conteneur racine
        final BorderPane root = new BorderPane();
        root.setPadding(new Insets(TOP_RIGHT_BOTTOM_LEFT));
        // 2. Placement de la barre de navigation des mois en haut (TOP)
        final HBox navigateurMois = creerNavigateurMois();
        root.setTop(navigateurMois);

        // 3. Configuration du TableView des opérations au centre
        setupOperationsView();
        root.setCenter(operationsView);

        root.setBottom(creerBarreBas());

        final Scene dialogScene = new Scene(root, WINDOWS_WIDTH, WINDOWS_HEIGHT);
        setScene(dialogScene);
    }

    @Override
    protected HBox creerNavigateurMois() {
        final HBox navBar = new HBox(SPACING);
        navBar.setPadding(new Insets(TOP_RIGHT_BOTTOM_LEFT));
        navBar.setAlignment(Pos.CENTER);
        creerNavigateurMois(navBar, null, null, null);

        return navBar;
    }

    @Override
    protected void creerNavigateurMois(final HBox navBar, final Button btnPrevious,
                                       final Label lblMonthYear, final Button btnNext) {
        final ComboBox<Nature> natureCombo = new ComboBox<>();
        natureCombo.setConverter(new StringConverter<>() {
            @Override
            public String toString(final Nature nature) {
                return nature == null ? "" : nature.libelle(); // Ce qui s'affiche à l'écran
            }

            @Override
            public Nature fromString(final String string) {
                return null; // Non utilisé pour un ComboBox standard non éditable
            }
        });
        natureCombo.valueProperty().addListener((obs, oldValue, newValue) -> {
            if (newValue != null) {
                // 1. Mettre à jour l'ID cible selon l'objet sélectionné
                // (par exemple : targetId = newValue.id();)
                idNature = newValue.id();
                operationsMoisEnCours.clear();
                // 2. Recharger les données du tableau en bas
                chargerOperations();
            }
        });
        natureCombo.getItems().addAll(natures);
        final Nature nature = natures.stream().filter(c -> c.id() == idNature).findFirst()
                .orElse(natures.getFirst());
        natureCombo.setValue(nature);
        idNature = nature.id();
        navBar.getChildren().addAll(new Label("Nature:"), natureCombo);
    }

    @Override
    protected void chargerOperations() {
        // 💡 Via repository :
        final List<OperationAffichage> operationAffichages =
                calculParMois.genererListeOperationsPourNature(idNature);
        // Mise à jour de l'ObservableList : le TableView se rafraîchit tout seul
        operationsList.setAll(operationAffichages);
    }

    @Override
    protected void setupOperationsView() {
        final TableColumn<OperationAffichage, LocalDate> colDateDebut =
                new TableColumn<>("Date Debut");
        colDateDebut.setCellValueFactory(
                data -> new ReadOnlyObjectWrapper<>(data.getValue().debut()));
        colDateDebut.setPrefWidth(PREF_WIDTH_COL);
        final TableColumn<OperationAffichage, LocalDate> colDateFin = new TableColumn<>("Date Fin");
        colDateFin.setCellValueFactory(data -> new ReadOnlyObjectWrapper<>(data.getValue().fin()));
        colDateFin.setPrefWidth(PREF_WIDTH_COL);

        final TableColumn<OperationAffichage, String> colLabel = new TableColumn<>("Libellé");
        colLabel.setCellValueFactory(data -> new ReadOnlyObjectWrapper<>(data.getValue().label()));
        colLabel.setPrefWidth(PREF_WIDTH);

        final TableColumn<OperationAffichage, BigDecimal> colMontant = new TableColumn<>("Montant");
        colMontant.setCellValueFactory(
                data -> new ReadOnlyObjectWrapper<>(data.getValue().montant()));
        colMontant.setPrefWidth(PREF_WIDTH_COL);

        formatterColonneMontant(colMontant);

        final TableColumn<OperationAffichage, TypeTransaction> colType = new TableColumn<>("Type");
        colType.setCellValueFactory(
                data -> new ReadOnlyObjectWrapper<>(data.getValue().typeTransaction()));
        colType.setPrefWidth(PREF_WIDTH_COL);

        final TableColumn<OperationAffichage, TypeFrequence> colFreq =
                new TableColumn<>("Fréquence");
        colFreq.setCellValueFactory(
                data -> new ReadOnlyObjectWrapper<>(data.getValue().typeFrequence()));
        colFreq.setPrefWidth(PREF_WIDTH_COL);

        final TableColumn<OperationAffichage, UUID> colVirement = new TableColumn<>("Virement");
        colVirement.setCellValueFactory(
                data -> new ReadOnlyObjectWrapper<>(data.getValue().virement()));
        colVirement.setPrefWidth(PREF_WIDTH_COL);

        final TableColumn<OperationAffichage, Compte> colCompte = new TableColumn<>("Compte");
        colCompte.setCellValueFactory(
                data -> new ReadOnlyObjectWrapper<>(mapCompte.get(data.getValue().id_compte())));
        colCompte.setPrefWidth(PREF_WIDTH);
        colCompte.setCellFactory(column -> new TableCell<>() {
            @Override
            protected void updateItem(final Compte item, final boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setStyle("");
                } else {
                    setText(item.nom());
                }
            }
        });
        final List<TableColumn<OperationAffichage, ?>> ordreColonnes =
                List.of(colCompte, colDateDebut, colDateFin, colLabel, colMontant, colType, colFreq,
                        colVirement);

        operationsView.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        operationsView.getColumns().addAll(ordreColonnes);
        // Tri par défaut : par date (du plus ancien au plus récent, ou .reversed() pour
        // l'inverse)
        operationsTriees.setComparator(Comparator.comparing(OperationAffichage::debut)
                .thenComparing(OperationAffichage::typeTransaction)
                .thenComparing(OperationAffichage::id));
        gererLesInteractions();
        // On associe le SortedList (et non plus la liste brute) au TableView
        operationsView.setItems(operationsTriees);
    }

    @Override
    protected List<TableColumn<OperationAffichage, ?>> recupererColonnesOrdonnees(
            final TableColumn<OperationAffichage, ?> colDate,
            final TableColumn<OperationAffichage, ?> colLabel,
            final TableColumn<OperationAffichage, ?> colMontant,
            final TableColumn<OperationAffichage, ?> colType,
            final TableColumn<OperationAffichage, ?> colFreq) {
        return List.of();
    }

    @Override
    protected List<Button> ajoutEtOrdreBarreBas(final Button btnDuplicate,
                                                final Button btnDuplicateVirement,
                                                final Button btnClose) {
        return List.of(btnDuplicate, btnDuplicateVirement, btnClose);
    }

    @Override
    protected OperationDialog createOperationDialog(final OperationAffichage operationToEdit,
                                                    final boolean duplicate) {
        return new OperationDialog(this, comptes, natures, operationToEdit.id_compte(), idNature,
                operationToEdit, duplicate, dateParDefautPourMoisCourant());
    }

    @Override
    protected VirementDialog createVirementDialog(final VirementAffichage operationToEdit,
                                                  final boolean duplicate) {
        return new VirementDialog(this, comptes, operationToEdit.operationAffichage().id_compte(),
                operationToEdit, duplicate, dateParDefautPourMoisCourant());
    }

    @Override
    protected PerequationDialog createPerequationDialog(final Perequation perequation) {
        return new PerequationDialog(this, perequation.id_compte(), perequation, comptes,
                dateParDefautPourMoisCourant());
    }

}
