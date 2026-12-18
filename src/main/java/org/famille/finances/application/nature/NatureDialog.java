package org.famille.finances.application.nature;

import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.stage.Modality;
import javafx.stage.Stage;
import org.famille.finances.metier.dto.Nature;

import static org.famille.finances.application.transverse.OutilsJfx.GRID_GAP;
import static org.famille.finances.application.transverse.OutilsJfx.ID_EMPTY;
import static org.famille.finances.application.transverse.OutilsJfx.TOP_RIGHT_BOTTOM_LEFT;

public class NatureDialog extends Dialog<Nature> {

    private final TextField nameField = new TextField();

    public NatureDialog(final Stage ownerStage, final Nature nature) {
        // Lier la modale à la fenêtre parente et la rendre modale
        if (ownerStage != null) {
            initOwner(ownerStage);
            initModality(Modality.APPLICATION_MODAL);
        }
        final boolean isEditMode = (nature != null);
        setTitle(isEditMode ? "Modifier la id_nature" : "Nouvelle id_nature");
        setHeaderText(isEditMode ? "Mise à jour d'une Nature." : "Renseignez la Nature.");

        // 1. Définition des boutons de validation
        final ButtonType createButtonType =
                new ButtonType(isEditMode ? "Modifier" : "Créer", ButtonBar.ButtonData.OK_DONE);
        getDialogPane().getButtonTypes().addAll(createButtonType, ButtonType.CANCEL);

        // 2. Construction du formulaire (GridPane)
        final GridPane grid = new GridPane(GRID_GAP, GRID_GAP);
        grid.setPadding(new Insets(TOP_RIGHT_BOTTOM_LEFT));

        if (isEditMode) {
            nameField.setText(nature.libelle());
        } else {
            nameField.setPromptText("Ex : Dépenses alimentaires");
        }

        grid.add(new Label("Libellé de la Nature :"), 0, 0);
        grid.add(nameField, 1, 0);

        getDialogPane().setContent(grid);

        // 3. Validation basique : désactiver le bouton "Créer" si le nom est vide
        final Node createButton = getDialogPane().lookupButton(createButtonType);
        createButton.disableProperty().bind(nameField.textProperty().isEmpty());

        // 4. Conversion du résultat à la validation
        setResultConverter(dialogButton -> {
            if (dialogButton == createButtonType) {
                final String name = nameField.getText().trim();
                final long id = isEditMode ? nature.id() : ID_EMPTY;
                // Retourne ton objet métier prêt à être sauvegardé en base
                return new Nature(id, name);
            }
            return null;
        });
    }

}
