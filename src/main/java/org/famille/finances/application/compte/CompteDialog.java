package org.famille.finances.application.compte;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import org.famille.finances.application.compte.HistoriqueTauxDialog;
import org.famille.finances.application.transverse.OutilsJfx;
import org.famille.finances.metier.dto.Compte;
import org.famille.finances.metier.dto.TauxInteret;
import org.famille.finances.metier.dto.TypeCompte;
import org.famille.finances.metier.outils.GestionEuros;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Map;
import java.util.TreeMap;

import static org.famille.finances.application.transverse.OutilsJfx.DATE_FORMAT;
import static org.famille.finances.application.transverse.OutilsJfx.GRID_GAP;
import static org.famille.finances.application.transverse.OutilsJfx.ID_EMPTY;
import static org.famille.finances.application.transverse.OutilsJfx.TOP_RIGHT_BOTTOM_LEFT;

public class CompteDialog extends Dialog<Compte> {

    private final TextField nameField = new TextField();
    private final TextField balanceField = new TextField("0.0");
    private final ComboBox<TypeCompte> typeComboBox = new ComboBox<>();
    private final DatePicker compteDatePicker = new DatePicker();
    private final Label tauxActuelLabel = new Label();
    private final TreeMap<LocalDate, TauxInteret> tauxParDate = new TreeMap<>();
    private LocalDate datePlusAncienneModifTaux = null;

    public CompteDialog(final Stage ownerStage, final Compte compte) {
        // Lier la modale à la fenêtre parente et la rendre modale
        if (ownerStage != null) {
            initOwner(ownerStage);
            initModality(Modality.APPLICATION_MODAL);
        }
        final boolean isEditMode = (compte != null);
        setTitle(isEditMode ? "Modifier le compte" : "Nouveau compte bancaire");
        setHeaderText(isEditMode ? "Mise à jour des caractéristiques du compte." :
                "Renseignez les caractéristiques du compte.");

        // 1. Définition des boutons de validation
        final ButtonType createButtonType =
                new ButtonType(isEditMode ? "Modifier" : "Créer", ButtonBar.ButtonData.OK_DONE);
        getDialogPane().getButtonTypes().addAll(createButtonType, ButtonType.CANCEL);

        // 2. Construction du formulaire (GridPane)
        final GridPane grid = new GridPane(GRID_GAP, GRID_GAP);
        grid.setPadding(new Insets(TOP_RIGHT_BOTTOM_LEFT));

        typeComboBox.getItems().addAll(TypeCompte.values());
        if (isEditMode) {
            nameField.setText(compte.nom());
            balanceField.setText(String.valueOf(compte.balance_initial()));
            typeComboBox.setValue(compte.type());
            compteDatePicker.setPromptText("Date ouverture");
            compteDatePicker.setValue(compte.dateDebut());
            if (compte.taux_interets() != null) {
                tauxParDate.putAll(compte.taux_interets());
            }
        } else {
            nameField.setPromptText("Ex : Compte Courant Boursorama");
            balanceField.setText("0.0");
            compteDatePicker.setPromptText("Date ouverture");
            compteDatePicker.setValue(LocalDate.now(Clock.systemDefaultZone()));
            typeComboBox.getSelectionModel().select(TypeCompte.COURANT);
        }

        final Button btnGererTaux = new Button("Gérer les taux...");
        btnGererTaux.setOnAction(e -> ouvrirGestionTaux(ownerStage, compte));
        rafraichirAffichageTauxActuel(LocalDate.now(Clock.systemDefaultZone()));
        final HBox tauxBox = new HBox(10, tauxActuelLabel, btnGererTaux);
        tauxBox.setAlignment(Pos.CENTER_LEFT);

        grid.add(new Label("Nom du compte :"), 0, 0);
        grid.add(nameField, 1, 0);
        grid.add(new Label("Solde initial (€) :"), 0, 1);
        grid.add(balanceField, 1, 1);
        grid.add(new Label("Date d'ouverture :"), 0, 2);
        grid.add(compteDatePicker, 1, 2);
        grid.add(new Label("Type :"), 0, 3);
        grid.add(typeComboBox, 1, 3);
        grid.add(new Label("Taux d'intérêts :"), 0, 4);
        grid.add(tauxBox, 1, 4);

        getDialogPane().setContent(grid);

        // 3. Validation basique : désactiver le bouton "Créer" si le nom est vide
        final Node createButton = getDialogPane().lookupButton(createButtonType);
        createButton.disableProperty().bind(nameField.textProperty().isEmpty());

        // 4. Conversion du résultat à la validation
        gererLesInteractions(compte, createButtonType, isEditMode);
    }

    private void ouvrirGestionTaux(final Stage ownerStage, final Compte compte) {
        final long idCompte = (compte != null) ? compte.id() : ID_EMPTY;
        final HistoriqueTauxDialog dialog =
                new HistoriqueTauxDialog(ownerStage, idCompte, tauxParDate);
        dialog.showAndWait().ifPresent(resultat -> {
            tauxParDate.clear();
            tauxParDate.putAll(resultat.tauxMisAJour());
            if (resultat.datePlusAncienneModif() != null && (datePlusAncienneModifTaux == null ||
                    resultat.datePlusAncienneModif().isBefore(datePlusAncienneModifTaux))) {
                datePlusAncienneModifTaux = resultat.datePlusAncienneModif();
            }

            rafraichirAffichageTauxActuel(LocalDate.now(Clock.systemDefaultZone()));
        });
    }

    private void rafraichirAffichageTauxActuel(final LocalDate dateReference) {
        final Map.Entry<LocalDate, TauxInteret> entreeActive =
                tauxParDate.floorEntry(dateReference);
        if (entreeActive == null) {
            tauxActuelLabel.setText("Aucun taux actif");
            return;
        }
        final BigDecimal pourcentage = entreeActive.getValue().taux();
        tauxActuelLabel.setText(
                String.format("%s %% (depuis le %s)", OutilsJfx.decimalFormat().format(pourcentage),
                        entreeActive.getKey().format(DATE_FORMAT)));
    }

    private void gererLesInteractions(final Compte compte, final ButtonType createButtonType,
                                      final boolean isEditMode) {
        setResultConverter(dialogButton -> {
            if (dialogButton == createButtonType) {
                try {
                    final String name = nameField.getText().trim();
                    final BigDecimal initialBalance =
                            GestionEuros.depuisDoubleString(balanceField.getText());
                    final LocalDate dateOuverture = compteDatePicker.getValue();
                    final TypeCompte type = typeComboBox.getValue();
                    final TreeMap<LocalDate, TauxInteret> taux = new TreeMap<>(tauxParDate);
                    final long id = isEditMode ? compte.id() : ID_EMPTY;
                    // Retourne objet métier prêt à être sauvegardé en base
                    return new Compte(id, name, initialBalance, dateOuverture, type, taux);
                } catch (NumberFormatException _) {
                    // Gestion simple de l'erreur de saisie du montant
                    OutilsJfx.showAlert("Erreur de saisie",
                            "Le solde initial doit être un nombre valide.");
                    return null;
                }
            }
            return null;
        });
    }

    public LocalDate getDatePlusAncienneModifTaux() {
        return datePlusAncienneModifTaux;
    }

}
