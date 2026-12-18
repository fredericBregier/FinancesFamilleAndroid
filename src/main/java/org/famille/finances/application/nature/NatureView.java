package org.famille.finances.application.nature;

import jakarta.enterprise.context.ApplicationScoped;
import javafx.beans.binding.Bindings;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import org.famille.finances.metier.dto.Compte;
import org.famille.finances.metier.dto.Nature;
import org.famille.finances.metier.proxy.JfxMetierInterface;
import org.famille.finances.metier.usecase.CalculDeltaAjustement;
import org.famille.finances.metier.usecase.CalculParMois;
import org.famille.finances.metier.usecase.VirementService;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.famille.finances.application.transverse.OutilsJfx.FX_FONT_STYLE_TITLE;
import static org.famille.finances.application.transverse.OutilsJfx.PREF_WIDTH;
import static org.famille.finances.application.transverse.OutilsJfx.SPACING;
import static org.famille.finances.application.transverse.OutilsJfx.TOP_RIGHT_BOTTOM_LEFT;

@ApplicationScoped
public class NatureView {
    // On transforme la liste Java classique en ObservableList (magie réactive JavaFX)
    private final ObservableList<Nature> natureObservableList = FXCollections.observableArrayList();
    private final List<Compte> compteList = new ArrayList<>();
    private final TableView<Nature> tableView = new TableView<>();
    private final VBox vbox = new VBox(SPACING);
    private final JfxMetierInterface jfxMetierInterface;
    private final CalculParMois calculParMois;
    private final CalculDeltaAjustement calculDeltaAjustement;
    private final VirementService virementService;

    public NatureView(final JfxMetierInterface jfxMetierInterface,
                      final CalculParMois calculParMois,
                      final CalculDeltaAjustement calculDeltaAjustement,
                      final VirementService virementService) {
        this.jfxMetierInterface = jfxMetierInterface;
        this.calculParMois = calculParMois;
        this.calculDeltaAjustement = calculDeltaAjustement;
        this.virementService = virementService;
    }


    // --- Vue 1 : Gestion des Natures ---
    public VBox afficherNaturesView() {
        vbox.setPadding(new Insets(TOP_RIGHT_BOTTOM_LEFT));
        final Label title = new Label("Vue : Natures & Opérations");
        title.setStyle(FX_FONT_STYLE_TITLE);

        // Création du TableView typé avec notre classe TransactionRow
        tableView.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);

        // --- Définition des Colonnes ---
        final TableColumn<Nature, String> colLabel = new TableColumn<>("Libellé");
        colLabel.setCellValueFactory(
                data -> new ReadOnlyObjectWrapper<>(data.getValue().libelle()));
        colLabel.setPrefWidth(PREF_WIDTH);

        gererLesInteractions();
        // Ajout des colonnes au tableau
        tableView.getColumns().add(colLabel);

        // --- Chargement des données ---
        recupererLesComptes();
        recupererLesNatures();

        // On injecte les données dans le tableau
        tableView.setItems(natureObservableList);

        // Pour que le tableau prenne bien toute la place disponible
        VBox.setVgrow(tableView, Priority.ALWAYS);

        vbox.getChildren().addAll(title, tableView);
        return vbox;
    }

    private void gererLesInteractions() {
        tableView.setRowFactory(tv -> {
            final TableRow<Nature> row = new TableRow<>();
            row.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && (!row.isEmpty())) {
                    afficherDetail(row.getItem());
                }
            });
            final ContextMenu contextMenu = new ContextMenu();
            final MenuItem deleteItem = new MenuItem("Supprimer la Nature");

            deleteItem.setOnAction(e -> {
                if (!row.isEmpty()) {
                    handleDeleteNature(row.getItem());
                }
            });

            contextMenu.getItems().add(deleteItem);

            final MenuItem detailItem = new MenuItem("Afficher le détail par mois");
            detailItem.setOnAction(e -> {
                if (!row.isEmpty()) {
                    afficherDetail(row.getItem());
                }
            });
            contextMenu.getItems().add(detailItem);

            final MenuItem resumeItem = new MenuItem("Afficher le résumé par Nature");
            resumeItem.setOnAction(e -> {
                if (!row.isEmpty()) {
                    afficherResume(row.getItem());
                }
            });
            contextMenu.getItems().add(resumeItem);

            row.contextMenuProperty()
                    .bind(Bindings.when(row.emptyProperty()).then((ContextMenu) null)
                            .otherwise(contextMenu));
            return row;
        });
        handleKeyPressed();
    }

    private void recupererLesComptes() {
        // On appelle notre fonction de base de données
        compteList.clear();
        compteList.addAll(jfxMetierInterface.listerComptes());
    }

    private void recupererLesNatures() {
        // On appelle notre fonction de base de données
        natureObservableList.setAll(jfxMetierInterface.listerNatures());
    }

    private void afficherDetail(final Nature selection) {
        // On récupère l'ID caché et on ouvre la nouvelle vue
        final long idMasque = selection.id();
        new DetailNatureStage(compteList, idMasque, natureObservableList, jfxMetierInterface,
                calculParMois, calculDeltaAjustement, virementService).showAndWait();
    }

    private void handleDeleteNature(final Nature toDelete) {
        final Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        // Récupération dynamique de la fenêtre parente (Stage) depuis la vue actuelle (cette VBox)
        if (vbox.getScene() != null && vbox.getScene().getWindow() != null) {
            alert.initOwner(vbox.getScene().getWindow());
        }
        alert.setTitle("Suppression d'une Nature");
        alert.setHeaderText("Confirmer la suppression de la Nature « " + toDelete.libelle() + " »");
        alert.setContentText(
                "Attention : cette action supprimera également toutes les opérations liées à " +
                        "cette Nature de manière définitive.");

        alert.showAndWait().ifPresent(response -> {
            if (response == ButtonType.OK) {
                // 1. Suppression en base de données (le service gère la cascade des opérations)
                jfxMetierInterface.supprimerNatureEtDependances(toDelete);

                // 2. Retrait direct de la liste observable pour rafraîchir l'affichage
                // instantanément
                natureObservableList.remove(toDelete);
            }
        });
    }

    private void afficherResume(final Nature selection) {
        // On récupère l'ID caché et on ouvre la nouvelle vue
        final long idMasque = selection.id();
        new ResumeNatureStage(compteList, idMasque, natureObservableList, jfxMetierInterface,
                calculParMois, calculDeltaAjustement, virementService).showAndWait();
    }

    private void handleKeyPressed() {
        // 2. Touche Supprimer (DELETE / BACK_SPACE) au clavier
        tableView.setOnKeyPressed(event -> {
            final Nature selected = tableView.getSelectionModel().getSelectedItem();
            if (selected != null &&
                    (event.getCode() == KeyCode.DELETE || event.getCode() == KeyCode.BACK_SPACE)) {
                handleDeleteNature(selected);
            } else if (event.getCode() == KeyCode.ESCAPE) {
                tableView.getSelectionModel().clearSelection();
            } else if (selected != null && event.getCode() == KeyCode.ENTER) {
                if (event.isAltDown()) {
                    afficherResume(selected);
                } else if (!event.isControlDown() && !event.isShiftDown()) {
                    afficherDetail(selected);
                }
            }
            event.consume();
        });
    }

    public void refresh() {
        recupererLesComptes();
        recupererLesNatures();
    }

    // --- Exemple de Fenêtre Modale (Pop-up pour creer une Nature) ---
    public void gererAjoutNature(final Stage ownerStage) {
        final Nature select = tableView.getSelectionModel().getSelectedItem();
        final NatureDialog dialog = new NatureDialog(ownerStage, select);

        // Affiche la modale et attend que l'utilisateur valide ou annule
        final Optional<Nature> result = dialog.showAndWait();
        if (result.isPresent()) {
            Nature nature = result.get();
            // 1. Ici, cas d'usage / repository pour sauvegarder en base
            if (select == null) {
                nature = jfxMetierInterface.creerNature(nature.libelle());
            } else {
                jfxMetierInterface.mettreAJourNature(nature);
            }

            // 2. Met à jour ton ObservableList pour que le TableView s'actualise tout seul
            if (select == null) {
                natureObservableList.add(nature);
            } else {
                final int index = natureObservableList.indexOf(select);
                if (index >= 0) {
                    natureObservableList.set(index, nature);
                }
            }
        }
    }
}
