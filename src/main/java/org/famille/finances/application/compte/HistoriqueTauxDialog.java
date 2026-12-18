package org.famille.finances.application.compte;

import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import org.famille.finances.application.transverse.OutilsJfx;
import org.famille.finances.metier.dto.TauxInteret;
import org.famille.finances.metier.outils.GestionEuros;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.TreeMap;

import static org.famille.finances.application.transverse.OutilsJfx.DATE_FORMAT;
import static org.famille.finances.application.transverse.OutilsJfx.GRID_GAP;
import static org.famille.finances.application.transverse.OutilsJfx.ID_EMPTY;
import static org.famille.finances.application.transverse.OutilsJfx.PREF_WIDTH;
import static org.famille.finances.application.transverse.OutilsJfx.PREF_WIDTH_COL;
import static org.famille.finances.application.transverse.OutilsJfx.TOP_RIGHT_BOTTOM_LEFT;

public class HistoriqueTauxDialog extends Dialog<HistoriqueTauxDialog.ResultatTaux> {

    private final long idCompte;
    private final ObservableList<TauxInteret> items = FXCollections.observableArrayList();
    private final TableView<TauxInteret> table = new TableView<>(items);
    private final DatePicker dateEffetPicker =
            new DatePicker(LocalDate.now(Clock.systemDefaultZone()));
    private final TextField tauxField = new TextField();
    private LocalDate datePlusAncienneModif;

    public HistoriqueTauxDialog(final Stage ownerStage, final long idCompte,
                                final TreeMap<LocalDate, TauxInteret> existants) {
        this.idCompte = idCompte;
        if (ownerStage != null) {
            initOwner(ownerStage);
            initModality(Modality.APPLICATION_MODAL);
        }
        setTitle("Historique des taux d'intérêt");
        setHeaderText("Ajoutez ou modifiez les taux annuels (%) à leur date d'effet.");

        if (existants != null) {
            items.addAll(existants.values());
            items.sort(Comparator.comparing(TauxInteret::dateTaux)
                    .reversed()); // Adapter au nom de ton accesseur
        }

        final ButtonType okButtonType = new ButtonType("Valider", ButtonBar.ButtonData.OK_DONE);
        getDialogPane().getButtonTypes().addAll(okButtonType, ButtonType.CANCEL);

        preparerTableDesTaux();

        tauxField.setPromptText("Ex : 2.5");
        tauxField.setPrefWidth(PREF_WIDTH_COL);

        final Button btnAjouterOuMaj = new Button("Enregistrer");
        btnAjouterOuMaj.setOnAction(e -> ajouterOuMettreAJour());

        final Button btnSupprimer = new Button("Supprimer");
        btnSupprimer.setOnAction(e -> supprimerSelection());

        final HBox formBar =
                new HBox(GRID_GAP, new Label("Date :"), dateEffetPicker, new Label("Taux (%) :"),
                        tauxField, btnAjouterOuMaj, btnSupprimer);
        formBar.setPadding(new Insets(GRID_GAP));

        final BorderPane root = new BorderPane();
        root.setPadding(new Insets(TOP_RIGHT_BOTTOM_LEFT));
        root.setCenter(table);
        root.setBottom(formBar);
        getDialogPane().setContent(root);

        setResultConverter(btn -> {
            if (btn == okButtonType) {
                final TreeMap<LocalDate, TauxInteret> map = new TreeMap<>();
                for (final TauxInteret t : items) {
                    map.put(t.dateTaux(), t);
                }
                return new ResultatTaux(map, datePlusAncienneModif);
            }
            return null;
        });
    }

    private void preparerTableDesTaux() {
        final TableColumn<TauxInteret, LocalDate> colDate = new TableColumn<>("Date d'effet");
        colDate.setCellValueFactory(d -> new ReadOnlyObjectWrapper<>(d.getValue().dateTaux()));
        colDate.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(final LocalDate date, final boolean empty) {
                super.updateItem(date, empty);
                setText((empty || date == null) ? null : date.format(DATE_FORMAT));
            }
        });

        final TableColumn<TauxInteret, BigDecimal> colTaux = new TableColumn<>("Taux annuel (%)");
        colTaux.setCellValueFactory(d -> new ReadOnlyObjectWrapper<>(d.getValue().taux()));
        colTaux.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(final BigDecimal val, final boolean empty) {
                super.updateItem(val, empty);
                setText((empty || val == null) ? null :
                        OutilsJfx.decimalFormat().format(val) + " %");
            }
        });

        table.getColumns().add(colDate);
        table.getColumns().add(colTaux);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.setPrefHeight(PREF_WIDTH);

        table.getSelectionModel().selectedItemProperty().addListener((obs, oldVal, sel) -> {
            if (sel != null) {
                dateEffetPicker.setValue(sel.dateTaux());
                tauxField.setText(String.valueOf(sel.taux()));
            }
        });
    }

    private void ajouterOuMettreAJour() {
        final LocalDate date = dateEffetPicker.getValue();
        if (date == null) {
            OutilsJfx.showAlert("Date manquante", "Veuillez choisir une date d'effet.");
            return;
        }
        final BigDecimal tauxVal;
        try {
            tauxVal = GestionEuros.depuisDoubleString(tauxField.getText());
        } catch (NumberFormatException _) {
            OutilsJfx.showAlert("Taux invalide",
                    "Veuillez saisir un pourcentage numérique valide.");
            return;
        }

        final TauxInteret existant = table.getSelectionModel().getSelectedItem();
        final long idTaux = (existant != null) ? existant.id() : ID_EMPTY;
        if (existant != null && !existant.dateTaux().equals(date)) {
            marquerDateModif(existant.dateTaux());
            items.remove(existant);
        }
        items.add(new TauxInteret(idTaux, idCompte, date, tauxVal));
        items.sort(Comparator.comparing(TauxInteret::dateTaux).reversed());
        marquerDateModif(date);
        tauxField.clear();
        table.getSelectionModel().clearSelection();
    }

    private void supprimerSelection() {
        final TauxInteret sel = table.getSelectionModel().getSelectedItem();
        if (sel != null) {
            marquerDateModif(sel.dateTaux());
            items.remove(sel);
            table.getSelectionModel().clearSelection();
        }
    }

    private void marquerDateModif(final LocalDate date) {
        if (datePlusAncienneModif == null || date.isBefore(datePlusAncienneModif)) {
            datePlusAncienneModif = date;
        }
    }

    public record ResultatTaux(TreeMap<LocalDate, TauxInteret> tauxMisAJour,
                               LocalDate datePlusAncienneModif) {
    }
}