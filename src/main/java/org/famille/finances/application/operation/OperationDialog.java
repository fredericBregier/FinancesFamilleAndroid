package org.famille.finances.application.operation;

import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.util.StringConverter;
import org.famille.finances.application.transverse.OutilsJfx;
import org.famille.finances.metier.dto.Compte;
import org.famille.finances.metier.dto.Nature;
import org.famille.finances.metier.dto.OperationAffichage;
import org.famille.finances.metier.dto.TypeFrequence;
import org.famille.finances.metier.dto.TypeTransaction;
import org.famille.finances.metier.outils.GestionEuros;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import static org.famille.finances.application.transverse.OutilsJfx.GRID_GAP;
import static org.famille.finances.application.transverse.OutilsJfx.ID_EMPTY;
import static org.famille.finances.application.transverse.OutilsJfx.TOP_RIGHT_BOTTOM_LEFT;

public class OperationDialog extends Dialog<OperationAffichage> {

    private final TextField labelField = new TextField();
    private final TextField montantField = new TextField();
    private final ComboBox<Compte> accountComboBox = new ComboBox<>();
    private final ComboBox<TypeTransaction> typeComboBox = new ComboBox<>();
    private final ComboBox<TypeFrequence> frequenceComboBox = new ComboBox<>();
    private final Spinner<Integer> frequenceCountSpinner = new Spinner<>(1, 120, 1);
    private final ComboBox<Nature> natureComboBox = new ComboBox<>();
    private final DatePicker datePicker = new DatePicker(LocalDate.now(Clock.systemDefaultZone()));
    private final DatePicker datePickerFin =
            new DatePicker(LocalDate.now(Clock.systemDefaultZone()));
    private final Long existingOperationId; // null si création, id si édition

    public OperationDialog(final Stage ownerStage, final List<Compte> comptes,
                           final List<Nature> natures, final long compteId, final long natureId,
                           final OperationAffichage operationToEdit, final boolean duplication,
                           final LocalDate jourActuel) {
        this.existingOperationId = operationToEdit != null ? operationToEdit.id() : null;

        if (ownerStage != null) {
            initOwner(ownerStage);
            initModality(Modality.APPLICATION_MODAL);
        }

        if (duplication) {
            setTitle("Création d'un duplicat de l'opération");
        } else {
            setTitle(operationToEdit == null ? "Nouvelle opération" : "Modifier l'opération");
        }
        setHeaderText("Saisissez les détails de l'opération.");

        final ButtonType saveButtonType =
                new ButtonType("Enregistrer", ButtonBar.ButtonData.OK_DONE);
        getDialogPane().getButtonTypes().addAll(saveButtonType, ButtonType.CANCEL);

        final GridPane grid = new GridPane(GRID_GAP, GRID_GAP);
        grid.setPadding(new Insets(TOP_RIGHT_BOTTOM_LEFT));

        typeComboBox.getItems().addAll(TypeTransaction.values());

        frequenceComboBox.getItems().addAll(TypeFrequence.values());

        natureComboBox.getItems().addAll(natures);
        // Définition de la conversion pour l'affichage
        natureComboBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(final Nature nature) {
                // Ce qui s'affiche dans la liste et le champ sélectionné
                return nature == null ? "" : nature.libelle();
            }

            @Override
            public Nature fromString(final String string) {
                // Non utilisé pour un ComboBox standard non éditable,
                // mais obligatoire d'implémenter la méthode.
                return null;
            }
        });

        montantField.setPromptText("Ex : 45.00");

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

        // Pré-remplissage si mode édition
        if (operationToEdit != null) {
            datePicker.setValue(operationToEdit.debut());
            datePickerFin.setValue(operationToEdit.fin());
            labelField.setText(operationToEdit.label());
            montantField.setText(String.valueOf(operationToEdit.montant()));
            typeComboBox.setValue(operationToEdit.typeTransaction());
            frequenceComboBox.setValue(operationToEdit.typeFrequence());
            natureComboBox.setValue(
                    natures.stream().filter(o -> o.id() == operationToEdit.id_nature()).findFirst()
                            .orElse(natures.getFirst()));
            accountComboBox.setValue(
                    comptes.stream().filter(a -> a.id() == operationToEdit.id_compte()).findFirst()
                            .orElse(comptes.getFirst()));
        } else {
            datePicker.setValue(jourActuel);
            datePickerFin.setValue(null);
            typeComboBox.getSelectionModel().select(TypeTransaction.DEPENSE);
            frequenceComboBox.getSelectionModel().select(TypeFrequence.UNIQUE);
            final Nature targetNature = natures.stream().filter(a -> a.id() == natureId).findFirst()
                    .orElse(natures.getFirst());
            natureComboBox.setValue(targetNature);
            accountComboBox.setValue(comptes.stream().filter(a -> a.id() == compteId).findFirst()
                    .orElse(comptes.getFirst()));
        }

        grid.add(new Label("Compte :"), 0, 0);
        grid.add(accountComboBox, 1, 0);
        grid.add(new Label("Date Début :"), 0, 1);
        grid.add(datePicker, 1, 1);
        grid.add(new Label("Date Fin :"), 2, 1);
        grid.add(datePickerFin, 3, 1);
        grid.add(new Label("Libellé :"), 0, 2);
        grid.add(labelField, 1, 2);
        grid.add(new Label("Montant (€) :"), 0, 3);
        grid.add(montantField, 1, 3);
        grid.add(new Label("Type :"), 0, 4);
        grid.add(typeComboBox, 1, 4);
        grid.add(new Label("Nature :"), 0, 5);
        grid.add(natureComboBox, 1, 5);
        grid.add(new Label("Fréquence :"), 0, 6);
        grid.add(frequenceComboBox, 1, 6);
        grid.add(new Label("Répétitions :"), 2, 6);
        grid.add(frequenceCountSpinner, 3, 6);

        getDialogPane().setContent(grid);

        // Validation dynamique : désactive le bouton si le montant ou le libellé est vide
        final Node saveButton = getDialogPane().lookupButton(saveButtonType);
        saveButton.disableProperty().bind(labelField.textProperty().isEmpty()
                .or(montantField.textProperty().isEmpty()));

        gererLesInteractions(duplication, saveButtonType);
    }

    private void gererLesInteractions(final boolean duplication, final ButtonType saveButtonType) {
        setResultConverter(dialogButton -> {
            if (dialogButton == saveButtonType) {
                try {
                    final long accountId = accountComboBox.getValue().id();
                    final String label = labelField.getText().trim();
                    final BigDecimal montant =
                            GestionEuros.depuisDoubleString(montantField.getText());
                    final TypeTransaction type = typeComboBox.getValue();
                    final TypeFrequence freq = frequenceComboBox.getValue();
                    final Nature nature = natureComboBox.getValue();
                    final LocalDate date = datePicker.getValue();
                    final LocalDate dateFin = datePickerFin.getValue();
                    final int freqCount =
                            frequenceCountSpinner.getValue(); // Paramètre riche additionnel

                    // Si édition, on garde l'ID existant, sinon ID_EMPTY
                    final long idOp =
                            existingOperationId != null && !duplication ? existingOperationId :
                                    ID_EMPTY;

                    return new OperationAffichage(idOp, accountId, nature.id(), label, montant,
                            type, freq, date, freqCount, date, dateFin, null);
                } catch (NumberFormatException _) {
                    OutilsJfx.showAlert("Erreur de saisie",
                            "Le montant de l'opération doit être un nombre valide.");
                    return null;
                }
            }
            return null;
        });
    }
}