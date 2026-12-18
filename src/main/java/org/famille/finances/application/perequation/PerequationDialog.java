package org.famille.finances.application.perequation;

import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.util.StringConverter;
import org.famille.finances.application.transverse.OutilsJfx;
import org.famille.finances.metier.dto.Compte;
import org.famille.finances.metier.dto.Perequation;
import org.famille.finances.metier.dto.TypeTransaction;
import org.famille.finances.metier.outils.GestionEuros;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import static org.famille.finances.application.transverse.OutilsJfx.GRID_GAP;
import static org.famille.finances.application.transverse.OutilsJfx.ID_EMPTY;
import static org.famille.finances.application.transverse.OutilsJfx.TOP_RIGHT_BOTTOM_LEFT;

public class PerequationDialog extends Dialog<Perequation> {

    private final TextField labelField = new TextField("Péréquation de solde");
    private final TextField montantField = new TextField();
    private final DatePicker datePicker = new DatePicker(LocalDate.now(Clock.systemDefaultZone()));
    private final ComboBox<Compte> accountComboBox = new ComboBox<>();

    public PerequationDialog(final Stage ownerStage, final long idCompte,
                             final Perequation existant, final List<Compte> comptes,
                             final LocalDate jourActuel) {
        if (ownerStage != null) {
            initOwner(ownerStage);
            initModality(Modality.APPLICATION_MODAL);
        }

        setTitle(existant == null ? "Ajouter une Péréquation" : "Modifier une Péréquation");
        setHeaderText("Saisissez la Péréquation nécessaire pour refléter le solde réel.");

        final ButtonType saveButtonType =
                new ButtonType("Enregistrer", ButtonBar.ButtonData.OK_DONE);
        getDialogPane().getButtonTypes().addAll(saveButtonType, ButtonType.CANCEL);

        final GridPane grid = new GridPane(GRID_GAP, GRID_GAP);
        grid.setPadding(new Insets(TOP_RIGHT_BOTTOM_LEFT));

        accountComboBox.getItems().addAll(comptes);
        accountComboBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(final Compte compte) {
                // Ce qui s'affiche dans la liste et le champ sélectionné
                return compte == null ? "" : compte.nom();
            }

            @Override
            public Compte fromString(final String string) {
                // Non utilisé pour un ComboBox standard non éditable,
                // mais obligatoire d'implémenter la méthode.
                return null;
            }
        });

        montantField.setPromptText("Ex : 150.00");
        montantField.setTextFormatter(OutilsJfx.transformateurMontant());

        // Pré-remplissage si mode édition
        if (existant != null) {
            datePicker.setValue(existant.date());
            labelField.setText(existant.libelle());
            montantField.setText(String.valueOf(existant.montant_reel()));
            accountComboBox.setValue(
                    comptes.stream().filter(a -> a.id() == existant.id_compte()).findFirst()
                            .orElse(comptes.getFirst()));
        } else {
            datePicker.setValue(jourActuel);
            accountComboBox.setValue(comptes.stream().filter(a -> a.id() == idCompte).findFirst()
                    .orElse(comptes.getFirst()));
        }

        grid.add(new Label("Date :"), 0, 0);
        grid.add(datePicker, 1, 0);
        grid.add(new Label("Libellé :"), 0, 1);
        grid.add(labelField, 1, 1);
        grid.add(new Label("Montant (€) :"), 0, 2);
        grid.add(montantField, 1, 2);
        grid.add(new Label("Compte :"), 0, 3);
        grid.add(accountComboBox, 1, 3);

        getDialogPane().setContent(grid);

        final Node saveButton = getDialogPane().lookupButton(saveButtonType);
        saveButton.disableProperty().bind(montantField.textProperty().isEmpty());

        gererLesInteractions(saveButtonType, existant);
    }

    private void gererLesInteractions(final ButtonType saveButtonType, final Perequation existant) {
        setResultConverter(dialogButton -> {
            if (dialogButton == saveButtonType) {
                try {
                    final String label = labelField.getText().trim();
                    final BigDecimal montant =
                            GestionEuros.depuisDoubleString(montantField.getText());
                    final LocalDate date = datePicker.getValue();
                    final long compteIdSaisi = accountComboBox.getValue().id();
                    final long id = existant != null ? existant.id() : ID_EMPTY;
                    return new Perequation(id, compteIdSaisi, date, montant,
                            label.isEmpty() ? "Péréquation" : label, TypeTransaction.PEREQUATION,
                            false);
                } catch (NumberFormatException _) {
                    OutilsJfx.showAlert("Erreur de saisie",
                            "La Péréquation doit être un nombre valide.");
                    return null;
                }
            }
            return null;
        });
    }
}