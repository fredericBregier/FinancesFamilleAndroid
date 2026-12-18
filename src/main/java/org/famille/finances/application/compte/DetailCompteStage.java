package org.famille.finances.application.compte;

import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.util.StringConverter;
import org.famille.finances.application.operation.OperationDialog;
import org.famille.finances.application.operation.VirementDialog;
import org.famille.finances.application.perequation.PerequationDialog;
import org.famille.finances.application.transverse.AbstractDetailOperationStage;
import org.famille.finances.application.transverse.OutilsJfx;
import org.famille.finances.metier.dto.Compte;
import org.famille.finances.metier.dto.Nature;
import org.famille.finances.metier.dto.OperationAffichage;
import org.famille.finances.metier.dto.Perequation;
import org.famille.finances.metier.dto.TypeTransaction;
import org.famille.finances.metier.dto.VirementAffichage;
import org.famille.finances.metier.outils.GestionEuros;
import org.famille.finances.metier.proxy.JfxMetierInterface;
import org.famille.finances.metier.usecase.CalculDeltaAjustement;
import org.famille.finances.metier.usecase.CalculParMois;
import org.famille.finances.metier.usecase.VirementService;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.famille.finances.application.transverse.OutilsJfx.FX_ALIGNMENT_MONTANT;
import static org.famille.finances.application.transverse.OutilsJfx.ID_EMPTY;
import static org.famille.finances.application.transverse.OutilsJfx.PREF_WIDTH;
import static org.famille.finances.application.transverse.OutilsJfx.PREF_WIDTH_COL;
import static org.famille.finances.application.transverse.OutilsJfx.TOP_RIGHT_BOTTOM_LEFT;
import static org.famille.finances.application.transverse.OutilsJfx.WINDOWS_HEIGHT;
import static org.famille.finances.application.transverse.OutilsJfx.WINDOWS_WIDTH;

public class DetailCompteStage extends AbstractDetailOperationStage {
    private final Map<Long, Nature> mapNature = new HashMap<>();
    private long idCompte;
    private BigDecimal initialBalance;

    // Le constructeur reçoit directement l'ID
    public DetailCompteStage(final long idCompte, final List<Compte> comptes,
                             final List<Nature> natures,
                             final JfxMetierInterface jfxMetierInterface,
                             final CalculParMois calculParMois,
                             final CalculDeltaAjustement calculDeltaAjustement,
                             final VirementService virementService) {
        super(comptes, natures, jfxMetierInterface, calculParMois, calculDeltaAjustement,
                virementService);
        this.idCompte = idCompte;
        mapNature.putAll(
                natures.stream().collect(Collectors.toMap(Nature::id, Function.identity())));
        setTitle("Détails par Compte");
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
    protected void creerNavigateurMois(final HBox navBar, final Button btnPrevious,
                                       final Label lblMonthYear, final Button btnNext) {
        final Compte compte;
        final ComboBox<Compte> accountCombo = new ComboBox<>();
        accountCombo.setConverter(new StringConverter<>() {
            @Override
            public String toString(final Compte account) {
                return account == null ? "" : account.nom(); // Ce qui s'affiche à l'écran
            }

            @Override
            public Compte fromString(final String string) {
                return null; // Non utilisé pour un ComboBox standard non éditable
            }
        });
        accountCombo.valueProperty().addListener((obs, oldValue, newValue) -> {
            if (newValue != null) {
                // 1. Mettre à jour l'ID cible selon l'objet sélectionné
                // (par exemple : targetId = newValue.id();)
                idCompte = newValue.id();
                operationsMoisEnCours.clear();

                // 2. Recharger les données du tableau en bas
                chargerOperations();
            }
        });
        accountCombo.getItems().addAll(comptes);
        compte = comptes.stream().filter(c -> c.id() == idCompte).findFirst()
                .orElse(comptes.getFirst());
        accountCombo.setValue(compte);
        idCompte = compte.id();
        navBar.getChildren()
                .addAll(new Label("Compte:"), accountCombo, btnPrevious, lblMonthYear, btnNext);
    }

    @Override
    protected void chargerOperations() {
        final LocalDate startDate = anneeMoisCourant.atDay(1);
        final LocalDate endDate = anneeMoisCourant.atEndOfMonth();

        // 💡 Via repository :
        final Perequation perequation = calculParMois.dernierPerequation(startDate, idCompte);
        initialBalance = perequation.montant_reel();
        final List<OperationAffichage> operationAffichages =
                calculParMois.genererListeOperationsMois(idCompte, endDate, perequation);

        // Mise à jour de l'ObservableList : le TableView se rafraîchit tout seul
        operationsList.setAll(operationAffichages);
    }

    @Override
    protected List<TableColumn<OperationAffichage, ?>> recupererColonnesOrdonnees(
            final TableColumn<OperationAffichage, ?> colDate,
            final TableColumn<OperationAffichage, ?> colLabel,
            final TableColumn<OperationAffichage, ?> colMontant,
            final TableColumn<OperationAffichage, ?> colType,
            final TableColumn<OperationAffichage, ?> colFreq) {
        final TableColumn<OperationAffichage, Nature> colNature = new TableColumn<>("Nature");
        colNature.setCellValueFactory(
                data -> new ReadOnlyObjectWrapper<>(mapNature.get(data.getValue().id_nature())));
        colNature.setCellFactory(column -> new TableCell<>() {
            @Override
            protected void updateItem(final Nature item, final boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setStyle("");
                } else {
                    setText(item.libelle());
                }
            }
        });
        colNature.setPrefWidth(PREF_WIDTH);
        final TableColumn<OperationAffichage, BigDecimal> colSolde = ajouterColonneSolde();
        return List.of(colDate, colLabel, colNature, colMontant, colType, colFreq, colSolde);
    }

    private TableColumn<OperationAffichage, BigDecimal> ajouterColonneSolde() {
        final TableColumn<OperationAffichage, BigDecimal> colSolde;
        colSolde = new TableColumn<>("Solde");
        colSolde.setPrefWidth(PREF_WIDTH_COL);
        colSolde.setCellValueFactory(cellData -> {
            final OperationAffichage currentOp = cellData.getValue();

            // On part du solde initial du mois
            BigDecimal runningBalance = initialBalance;

            // On parcourt les opérations du tableau jusqu'à l'élément actuel
            for (final OperationAffichage op : operationsView.getItems()) {
                if (op.typeTransaction() == TypeTransaction.RECETTE) {
                    runningBalance = runningBalance.add(op.montant());
                } else if (op.typeTransaction() == TypeTransaction.DEPENSE) {
                    runningBalance = runningBalance.subtract(op.montant());
                } else if (op.typeTransaction() == TypeTransaction.INTERET) {
                    runningBalance = runningBalance.add(op.montant());
                } else {
                    // Perequation
                    runningBalance = op.montant();
                }
                if (op.equals(currentOp)) {
                    break;
                }
            }

            return new ReadOnlyObjectWrapper<>(GestionEuros.arrondirEuros(runningBalance));
        });
        colSolde.setCellFactory(column -> new TableCell<>() {
            @Override
            protected void updateItem(final BigDecimal montant, final boolean empty) {
                super.updateItem(montant, empty);
                if (empty || montant == null) {
                    setText(null);
                } else {
                    setText(OutilsJfx.decimalFormat().format(montant));
                    setStyle(FX_ALIGNMENT_MONTANT);
                }
            }
        });
        return colSolde;
    }

    @Override
    protected List<Button> ajoutEtOrdreBarreBas(final Button btnDuplicate,
                                                final Button btnDuplicateVirement,
                                                final Button btnClose) {
        final Button btnAddOperation = new Button("Nouvelle opération");
        btnAddOperation.setOnAction(e -> handleEditOrAddOperation(null, false));
        final Button btnAddVirement = new Button("Nouveau Virement");
        btnAddVirement.setOnAction(e -> handleEditOrAddVirement(null, false));
        final Button btnPerequation = new Button("Ajouter une Péréquation");
        btnPerequation.setOnAction(e -> ajouterPerequation());

        return List.of(btnAddOperation, btnDuplicate, btnPerequation, btnAddVirement,
                btnDuplicateVirement, btnClose);
    }

    @Override
    protected OperationDialog createOperationDialog(final OperationAffichage operationToEdit,
                                                    final boolean duplicate) {
        return new OperationDialog(this, comptes, natures, idCompte, ID_EMPTY, operationToEdit,
                duplicate, dateParDefautPourMoisCourant());
    }

    @Override
    protected VirementDialog createVirementDialog(final VirementAffichage operationToEdit,
                                                  final boolean duplicate) {
        return new VirementDialog(this, comptes, idCompte, operationToEdit, duplicate,
                dateParDefautPourMoisCourant());
    }

    @Override
    protected PerequationDialog createPerequationDialog(final Perequation perequation) {
        return new PerequationDialog(this, idCompte, perequation, comptes,
                dateParDefautPourMoisCourant());
    }

    private void ajouterPerequation() {
        final PerequationDialog dialog = createPerequationDialog(null);

        dialog.showAndWait().ifPresent(newAdjustment -> {
            // 1. Sauvegarde en base de données via le repository
            final Perequation perequation =
                    jfxMetierInterface.creerPerequationOuInteret(newAdjustment);

            // 2. Ajout dans la liste observable
            operationsMoisEnCours.add(perequation.transformePerequation());
            // 2. Rechargement du mois : recalcule les soldes linéaires et met à jour l'affichage
            calculDeltaAjustement.invalideDeltaCompte(newAdjustment.id_compte(),
                    newAdjustment.date());
            chargerOperations();
        });
    }

}
