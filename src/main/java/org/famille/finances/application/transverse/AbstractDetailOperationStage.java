package org.famille.finances.application.transverse;

import javafx.beans.binding.Bindings;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.SortedList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import org.famille.finances.application.operation.OperationDialog;
import org.famille.finances.application.operation.VirementDialog;
import org.famille.finances.application.perequation.PerequationDialog;
import org.famille.finances.application.transverse.OutilsJfx;
import org.famille.finances.metier.dto.Compte;
import org.famille.finances.metier.dto.Nature;
import org.famille.finances.metier.dto.Operation;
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
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import static org.famille.finances.application.transverse.OutilsJfx.FX_FONT_MOIS;
import static org.famille.finances.application.transverse.OutilsJfx.ID_EMPTY;
import static org.famille.finances.application.transverse.OutilsJfx.PREF_WIDTH;
import static org.famille.finances.application.transverse.OutilsJfx.PREF_WIDTH_COL;
import static org.famille.finances.application.transverse.OutilsJfx.SPACING;
import static org.famille.finances.application.transverse.OutilsJfx.TOP_RIGHT_BOTTOM_LEFT;

public abstract class AbstractDetailOperationStage extends Stage {

    protected final List<Compte> comptes;
    protected final List<Nature> natures;
    protected final ObservableList<OperationAffichage> operationsList =
            FXCollections.observableArrayList();
    // Le SortedList qui écoute la liste brute et la trie automatiquement
    protected final SortedList<OperationAffichage> operationsTriees =
            new SortedList<>(operationsList);
    protected final TableView<OperationAffichage> operationsView = new TableView<>();
    // Mock pour simuler la réponse de la base SQLite
    protected final List<OperationAffichage> operationsMoisEnCours = new ArrayList<>();
    protected final JfxMetierInterface jfxMetierInterface;
    protected final CalculParMois calculParMois;
    protected final CalculDeltaAjustement calculDeltaAjustement;
    protected final VirementService virementService;
    protected YearMonth anneeMoisCourant = YearMonth.now(Clock.systemDefaultZone());

    protected AbstractDetailOperationStage(final List<Compte> comptes, final List<Nature> natures,
                                           final JfxMetierInterface jfxMetierInterface,
                                           final CalculParMois calculParMois,
                                           final CalculDeltaAjustement calculDeltaAjustement,
                                           final VirementService virementService) {
        this.comptes = comptes;
        this.natures = natures;
        this.jfxMetierInterface = jfxMetierInterface;
        this.calculParMois = calculParMois;
        this.calculDeltaAjustement = calculDeltaAjustement;
        this.virementService = virementService;

        initModality(Modality.APPLICATION_MODAL); // Bloque la fenêtre principale tant qu'elle est
        // ouverte
        // 1. Utilisation d'un BorderPane comme conteneur racine
        final BorderPane root = new BorderPane();
        root.setPadding(new Insets(TOP_RIGHT_BOTTOM_LEFT));
    }

    // Méthode qui construit la barre de navigation
    protected HBox creerNavigateurMois() {
        final HBox navBar = new HBox(SPACING);
        navBar.setPadding(new Insets(TOP_RIGHT_BOTTOM_LEFT));
        navBar.setAlignment(Pos.CENTER);
        final Button btnPrevious = new Button("◀ Précédent");
        final Button btnNext = new Button("Suivant ▶");

        final Label lblMonthYear = new Label();
        lblMonthYear.setStyle(FX_FONT_MOIS);

        // Fonction pour mettre à jour le texte du label et recharger les données
        final Runnable updateView = getUpdateViewRunnable(lblMonthYear);

        // Actions des boutons
        btnPrevious.setOnAction(e -> {
            anneeMoisCourant = anneeMoisCourant.minusMonths(1);
            updateView.run();
        });

        btnNext.setOnAction(e -> {
            anneeMoisCourant = anneeMoisCourant.plusMonths(1);
            updateView.run();
        });
        creerNavigateurMois(navBar, btnPrevious, lblMonthYear, btnNext);

        afficherNomDuMois(lblMonthYear);

        return navBar;
    }

    private Runnable getUpdateViewRunnable(final Label lblMonthYear) {
        return () -> {
            afficherNomDuMois(lblMonthYear);
            operationsMoisEnCours.clear();
            // Déclenchement du rechargement des données à chaque changement de mois
            chargerOperations();
        };
    }

    protected abstract void creerNavigateurMois(final HBox navBar, final Button btnPrevious,
                                                final Label lblMonthYear, final Button btnNext);

    private void afficherNomDuMois(final Label lblMonthYear) {
        // Formatage lisible en français (ex: "novembre 2026")
        final String monthName =
                anneeMoisCourant.getMonth().getDisplayName(TextStyle.FULL, Locale.FRANCE);
        lblMonthYear.setText(
                monthName.substring(0, 1).toUpperCase() + monthName.substring(1) + " " +
                        anneeMoisCourant.getYear());
    }

    protected abstract void chargerOperations();

    protected void setupOperationsView() {
        final TableColumn<OperationAffichage, LocalDate> colDate = new TableColumn<>("Date");
        colDate.setCellValueFactory(data -> new ReadOnlyObjectWrapper<>(data.getValue().date()));
        colDate.setPrefWidth(PREF_WIDTH_COL);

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

        final List<TableColumn<OperationAffichage, ?>> ordreColonnes =
                recupererColonnesOrdonnees(colDate, colLabel, colMontant, colType, colFreq);


        operationsView.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        operationsView.getColumns().addAll(ordreColonnes);
        // Tri par défaut : par date (du plus ancien au plus récent, ou .reversed() pour
        // l'inverse)
        operationsTriees.setComparator(Comparator.comparing(OperationAffichage::date)
                .thenComparing(OperationAffichage::typeTransaction)
                .thenComparing(OperationAffichage::id));
        gererLesInteractions();
        // On associe le SortedList (et non plus la liste brute) au TableView
        operationsView.setItems(operationsTriees);
    }

    protected void formatterColonneMontant(
            final TableColumn<OperationAffichage, BigDecimal> colMontant) {
        // Formatter pour forcer 2 décimales et utiliser la virgule française
        colMontant.setCellFactory(column -> new TableCell<>() {
            @Override
            protected void updateItem(final BigDecimal montant, final boolean empty) {
                super.updateItem(montant, empty);
                if (empty || montant == null) {
                    setText(null);
                    setStyle("");
                } else {
                    setText(OutilsJfx.decimalFormat().format(montant));
                    final OperationAffichage row = getTableView().getItems().get(getIndex());

                    // Vérification si c'est une Perequation (par son type)
                    if (row.typeTransaction() == TypeTransaction.PEREQUATION) {
                        setStyle(OutilsJfx.FX_STYLE_PEREQUATION);
                    } else if (row.typeTransaction() == TypeTransaction.DEPENSE) {
                        setStyle(row.virement() != null ? OutilsJfx.FX_STYLE_DEPENSE_VIREMENT :
                                OutilsJfx.FX_STYLE_DEPENSE);
                    } else if (row.typeTransaction() == TypeTransaction.INTERET) {
                        setStyle(OutilsJfx.FX_STYLE_INTERET);
                    } else {
                        setStyle(row.virement() != null ? OutilsJfx.FX_STYLE_RECETTE_VIREMENT :
                                OutilsJfx.FX_STYLE_DEFAULT_RECETTE);
                    }
                }
            }
        });
    }

    protected abstract List<TableColumn<OperationAffichage, ?>> recupererColonnesOrdonnees(
            TableColumn<OperationAffichage, ?> colDate, TableColumn<OperationAffichage, ?> colLabel,
            TableColumn<OperationAffichage, ?> colMontant,
            TableColumn<OperationAffichage, ?> colType, TableColumn<OperationAffichage, ?> colFreq);

    protected void gererLesInteractions() {
        openrationsViewRawFactory();
        operationsViewKeyPressed();
    }

    private void operationsViewKeyPressed() {
        // 2. Gestion de la touche Supprimer (DELETE / BACK_SPACE) au clavier
        operationsView.setOnKeyPressed(event -> {
            final OperationAffichage selectedRow =
                    operationsView.getSelectionModel().getSelectedItem();
            if (selectedRow != null &&
                    (event.getCode() == KeyCode.DELETE || event.getCode() == KeyCode.BACK_SPACE)) {
                handleDelete(selectedRow);
            } else if (event.getCode() == KeyCode.ESCAPE) {
                operationsView.getSelectionModel().clearSelection();
            } else if (event.isShortcutDown() && event.getCode() == KeyCode.D &&
                    selectedRow != null && !isPerequationOuInteret(selectedRow)) {
                handleEditOrDuplicate(selectedRow, selectedRow, true);
            } else if (selectedRow != null && event.getCode() == KeyCode.ENTER &&
                    !event.isAltDown() && !event.isControlDown() && !event.isShiftDown()) {
                handleEditOrDuplicate(selectedRow, selectedRow, false);
            }

            event.consume();
        });
    }

    private void handleEditOrDuplicate(final OperationAffichage selectedRow,
                                       final OperationAffichage selectedRow1,
                                       final boolean duplicate) {
        if (selectedRow.virement() != null) {
            handleEditOrAddVirement(selectedRow1, duplicate);
        } else {
            handleEditOrAddOperation(selectedRow1, duplicate);
        }
    }

    private void handleDelete(final OperationAffichage selectedRow) {
        if (selectedRow.virement() != null) {
            handleDeleteVirement(selectedRow);
        } else {
            handleDeleteOperation(selectedRow);
        }
    }

    private void openrationsViewRawFactory() {
        // 1. Gestion du double-clic (Édition) et du clic droit (Menu contextuel)
        operationsView.setRowFactory(tv -> {
            final TableRow<OperationAffichage> row = new TableRow<>();
            // Création du menu contextuel
            final ContextMenu contextMenu = new ContextMenu();
            final MenuItem editItem = new MenuItem("Modifier");
            final MenuItem deleteItem = new MenuItem("Supprimer");
            final MenuItem duplicateItem = new MenuItem("Dupliquer");

            duplicateItem.setOnAction(e -> {
                if (!row.isEmpty()) {
                    handleEditOrDuplicate(row.getItem(), row.getItem(), true);
                }
            });
            editItem.setOnAction(e -> {
                if (!row.isEmpty()) {
                    handleEditOrDuplicate(row.getItem(), row.getItem(), false);
                }
            });

            deleteItem.setOnAction(e -> {
                if (!row.isEmpty()) {
                    handleDelete(row.getItem());
                }
            });

            contextMenu.getItems().addAll(editItem, new SeparatorMenuItem(), duplicateItem,
                    new SeparatorMenuItem(), deleteItem);

            // N'affiche le menu contextuel que sur les lignes non vides
            row.contextMenuProperty()
                    .bind(Bindings.when(row.emptyProperty()).then((ContextMenu) null)
                            .otherwise(contextMenu));
            row.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !row.isEmpty()) {
                    final OperationAffichage rowData = row.getItem();
                    handleEditOrDuplicate(row.getItem(), rowData, false);
                }
            });
            return row;
        });
    }

    protected void handleDeleteVirement(final OperationAffichage operationToDelete) {
        final Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.initOwner(this);
        alert.setTitle("Suppression d'un Virement");
        alert.setHeaderText("Confirmer la suppression");
        alert.setContentText(
                "Voulez-vous vraiment supprimer le Virement : « " + operationToDelete.label() +
                        " »  de " + operationToDelete.montant() + " ?");

        alert.showAndWait().ifPresent(response -> {
            if (response == ButtonType.OK) {
                // 1. Suppression effective en base de données via le repository
                if (!operationToDelete.typeFrequence().equals(TypeFrequence.UNIQUE)) {
                    if (!handleDeleteVirementRecurrente(operationToDelete)) {
                        // Refusé par l'utilisateur
                        return;
                    }
                } else {
                    virementService.supprimerVirement(operationToDelete);
                }
                // Suppression des Perequations et Interets à compter de cette date
                if (!operationToDelete.typeFrequence().equals(TypeFrequence.UNIQUE) &&
                        operationToDelete.id() != ID_EMPTY) {
                    final List<OperationAffichage> toDelete = operationsMoisEnCours.stream()
                            .filter(o -> o.id() == operationToDelete.id()).toList();
                    operationsMoisEnCours.removeAll(toDelete);
                } else {
                    operationsMoisEnCours.remove(operationToDelete);
                }
                calculDeltaAjustement.invalideDeltaCompte(operationToDelete.id_compte(),
                        operationToDelete.date());
                chargerOperations();
            }
        });
    }

    protected void handleDeleteOperation(final OperationAffichage operationToDelete) {
        final Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.initOwner(this);
        alert.setTitle("Suppression d'une opération");
        alert.setHeaderText("Confirmer la suppression");
        alert.setContentText(
                "Voulez-vous vraiment supprimer l'opération : « " + operationToDelete.label() +
                        " »  de " + operationToDelete.montant() + " ?");

        alert.showAndWait().ifPresent(response -> {
            if (response == ButtonType.OK) {
                final boolean isPerequationInteret = isPerequationOuInteret(operationToDelete);
                // 1. Suppression effective en base de données via le repository
                if (handleDeleteSqlOperation(operationToDelete, isPerequationInteret)) {
                    return;
                }
                if (!operationToDelete.typeFrequence().equals(TypeFrequence.UNIQUE) &&
                        operationToDelete.id() != ID_EMPTY) {
                    final List<OperationAffichage> toDelete = operationsMoisEnCours.stream()
                            .filter(o -> o.id() == operationToDelete.id()).toList();
                    operationsMoisEnCours.removeAll(toDelete);
                } else {
                    operationsMoisEnCours.remove(operationToDelete);
                }
                calculDeltaAjustement.invalideDeltaCompte(operationToDelete.id_compte(),
                        operationToDelete.date());
                chargerOperations();
            }
        });
    }

    private boolean handleDeleteSqlOperation(final OperationAffichage operationToDelete,
                                             final boolean isPerequationInteret) {
        if (!isPerequationInteret) {
            if (!operationToDelete.typeFrequence().equals(TypeFrequence.UNIQUE)) {
                if (!handleDeleteOperationRecurrente(operationToDelete)) {
                    // Refusé par l'utilisateur
                    return true;
                }
            } else {
                jfxMetierInterface.supprimerOperation(operationToDelete.id());
            }
        } else {
            jfxMetierInterface.supprimerPerequationOuInteret(operationToDelete.id());
        }
        // Suppression des Perequations et Interets à compter de cette date
        jfxMetierInterface.supprimerInteretsEtPerequationsDuLendemain(operationToDelete.id_compte(),
                operationToDelete.debut());
        return false;
    }

    protected boolean handleDeleteVirementRecurrente(final OperationAffichage operationToDelete) {
        final Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        // Récupération dynamique de la fenêtre parente (Stage) depuis la vue actuelle (cette VBox)
        if (getScene() != null && getScene().getWindow() != null) {
            alert.initOwner(getScene().getWindow());
        }
        alert.setTitle("Suppression d'un Virement récurrent");
        alert.setHeaderText(
                "Confirmer la suppression du Virement récurrent « " + operationToDelete.label() +
                        " »");
        alert.setContentText(
                "Attention : cette action supprimera également tous les virements associés " +
                        "passées ou futures et rechargera en conséquence le budget de ce compte.");

        final Optional<ButtonType> bouton = alert.showAndWait();
        if (bouton.isPresent() && bouton.get().equals(ButtonType.OK)) {
            virementService.supprimerVirement(operationToDelete);
            return true;
        }
        return false;
    }

    protected boolean handleDeleteOperationRecurrente(final OperationAffichage operationToDelete) {
        final Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        // Récupération dynamique de la fenêtre parente (Stage) depuis la vue actuelle (cette VBox)
        if (getScene() != null && getScene().getWindow() != null) {
            alert.initOwner(getScene().getWindow());
        }
        alert.setTitle("Suppression d'une opération récurrente");
        alert.setHeaderText("Confirmer la suppression de l'opération récurrente « " +
                operationToDelete.label() + " »");
        alert.setContentText(
                "Attention : cette action supprimera également toutes les opérations associées " +
                        "passées ou futures et rechargera en conséquence le budget de ce compte.");

        final Optional<ButtonType> bouton = alert.showAndWait();
        if (bouton.isPresent() && bouton.get().equals(ButtonType.OK)) {
            // Suppression des Perequations et Interets à compter de cette date
            jfxMetierInterface.supprimerOperationsRecurrentes(operationToDelete);
            return true;
        }
        return false;
    }

    protected HBox creerBarreBas() {
        final Button btnClose = new Button("Fermer");
        btnClose.setOnAction(e -> close());

        final Button btnDuplicate = new Button("Dupliquer opération");
        btnDuplicate.disableProperty().bind(Bindings.createBooleanBinding(() -> {
            final OperationAffichage selected =
                    operationsView.getSelectionModel().getSelectedItem();
            return selected == null || isPerequationOuInteret(selected);
        }, operationsView.getSelectionModel().selectedItemProperty()));
        btnDuplicate.setOnAction(e -> {
            final OperationAffichage selected =
                    operationsView.getSelectionModel().getSelectedItem();
            if (selected != null && !isPerequationOuInteret(selected)) {
                handleEditOrAddOperation(selected, true);
            }
        });

        final Button btnDuplicateVirement = new Button("Dupliquer Virement");
        btnDuplicateVirement.disableProperty().bind(Bindings.createBooleanBinding(() -> {
            final OperationAffichage selected =
                    operationsView.getSelectionModel().getSelectedItem();
            return selected == null || selected.virement() == null;
        }, operationsView.getSelectionModel().selectedItemProperty()));
        btnDuplicateVirement.setOnAction(e -> {
            final OperationAffichage selected =
                    operationsView.getSelectionModel().getSelectedItem();
            if (selected != null && selected.virement() != null) {
                handleEditOrAddVirement(selected, true);
            }
        });


        // Un espace flexible ou un espacement fixe entre les boutons
        final List<Button> ordreBouttons =
                ajoutEtOrdreBarreBas(btnDuplicate, btnDuplicateVirement, btnClose);
        final HBox bottomBar = new HBox(SPACING);
        bottomBar.getChildren().addAll(ordreBouttons);
        bottomBar.setAlignment(Pos.CENTER_RIGHT);
        bottomBar.setPadding(new Insets(TOP_RIGHT_BOTTOM_LEFT));
        return bottomBar;
    }

    protected boolean isPerequationOuInteret(final OperationAffichage operationAffichage) {
        return operationAffichage != null &&
                (operationAffichage.typeTransaction().equals(TypeTransaction.PEREQUATION) ||
                        operationAffichage.typeTransaction().equals(TypeTransaction.INTERET));
    }

    protected void handleEditOrAddOperation(final OperationAffichage operationToEdit,
                                            final boolean duplicate) {
        // Ouvre le dialogue en mode édition en lui passant l'opération existante
        if (isPerequationOuInteret(operationToEdit)) {
            handleEditOrAddPerequation(operationToEdit);
        } else {
            final OperationDialog dialog = createOperationDialog(operationToEdit, duplicate);

            dialog.showAndWait().ifPresent(updatedOperation -> {
                // 1. Mise à jour en base de données via le repository
                final OperationAffichage finalOp =
                        jfxMetierInterface.mettteAJourOperationOuInsertion(operationToEdit,
                                updatedOperation);
                if (finalOp != null) {
                    operationsMoisEnCours.add(finalOp);
                } else {
                    final OperationAffichage select =
                            operationsView.getSelectionModel().getSelectedItem();
                    final int index = operationsMoisEnCours.indexOf(select);
                    if (index >= 0) {
                        operationsMoisEnCours.set(index, updatedOperation);
                    } else {
                        operationsMoisEnCours.add(updatedOperation);
                    }
                }
                calculDeltaAjustement.invalideDeltaCompte(updatedOperation.id_compte(),
                        updatedOperation.date());
                // 2. Rechargement du mois : recalcule les soldes linéaires et met à jour
                // l'affichage
                chargerOperations();
            });
        }
    }

    protected void handleEditOrAddVirement(final OperationAffichage operationToEdit,
                                           final boolean duplicate) {
        // Ouvre le dialogue en mode édition en lui passant l'opération existante
        final VirementDialog dialog;
        if (operationToEdit != null) {
            final VirementAffichage virement = virementService.recupererVirement(operationToEdit);
            dialog = createVirementDialog(virement, duplicate);
        } else {
            dialog = createVirementDialog(null, duplicate);
        }

        dialog.showAndWait().ifPresent(updatedVirement -> {
            // 1. Mise à jour en base de données via le repository
            final OperationAffichage finalOp;
            if (operationToEdit == null || duplicate) {
                final Operation operation =
                        virementService.creerVirement(updatedVirement.operationAffichage(),
                                updatedVirement.id_compte_cible());
                finalOp = operation.transforme(updatedVirement.operationAffichage().date());
            } else {
                final Operation operation =
                        virementService.modifierVirement(updatedVirement.operationAffichage(),
                                updatedVirement.id_compte_cible());
                finalOp = operation.transforme(updatedVirement.operationAffichage().date());
            }

            if (operationToEdit == null || duplicate) {
                operationsMoisEnCours.add(finalOp);
            } else {
                final OperationAffichage select =
                        operationsView.getSelectionModel().getSelectedItem();
                final int index = operationsMoisEnCours.indexOf(select);
                if (index >= 0) {
                    operationsMoisEnCours.set(index, updatedVirement.operationAffichage());
                } else {
                    operationsMoisEnCours.add(updatedVirement.operationAffichage());
                }
            }
            // 2. Rechargement du mois : recalcule les soldes linéaires et met à jour
            // l'affichage
            chargerOperations();
        });
    }

    protected abstract List<Button> ajoutEtOrdreBarreBas(final Button btnDuplicate,
                                                         final Button btnDuplicateVirement,
                                                         final Button btnClose);

    protected void handleEditOrAddPerequation(final OperationAffichage operationToEdit) {
        final Perequation perequation = operationToEdit.transformePerequation();
        if (perequation.isAutomatique()) {
            OutilsJfx.showAlert("Modification d'une Péréquation",
                    "Impossible de modifier une " + "Péréquation automatique");
            return;
        }
        final PerequationDialog dialog = createPerequationDialog(perequation);
        dialog.showAndWait().ifPresent(updatedOperation -> {
            // 1. Mise à jour en base de données via le repository
            final OperationAffichage finalOp =
                    jfxMetierInterface.mettteAJourOuInsertionPerequation(operationToEdit,
                            updatedOperation);
            if (finalOp != null) {
                operationsMoisEnCours.add(finalOp);
            } else {
                final OperationAffichage select =
                        operationsView.getSelectionModel().getSelectedItem();
                final int index = operationsMoisEnCours.indexOf(select);
                final OperationAffichage updated =
                        updatedOperation.type().equals(TypeTransaction.INTERET) ?
                                updatedOperation.transformeInteret() :
                                updatedOperation.transformePerequation();
                if (index >= 0) {
                    operationsMoisEnCours.set(index, updated);
                } else {
                    operationsMoisEnCours.add(updated);
                }
            }
            calculDeltaAjustement.invalideDeltaCompte(updatedOperation.id_compte(),
                    updatedOperation.date());
            // 2. Rechargement du mois : recalcule les soldes linéaires et met à jour
            // l'affichage
            chargerOperations();
        });
    }

    protected abstract OperationDialog createOperationDialog(
            final OperationAffichage operationToEdit, final boolean duplicate);

    protected abstract VirementDialog createVirementDialog(final VirementAffichage operationToEdit,
                                                           final boolean duplicate);

    protected abstract PerequationDialog createPerequationDialog(final Perequation perequation);

    protected LocalDate dateParDefautPourMoisCourant() {
        final LocalDate aujourdHui = LocalDate.now(Clock.systemDefaultZone());
        final YearMonth moisActuel = YearMonth.from(aujourdHui);

        if (anneeMoisCourant.equals(moisActuel)) {
            // Si on consulte le mois en cours, garder la date du jour est souvent le plus naturel
            return aujourdHui;
        }
        // Sinon, proposer le 1er du mois consulté (ou aujourd'hui clampé à la fin du mois)
        return anneeMoisCourant.atDay(1);
    }
}
