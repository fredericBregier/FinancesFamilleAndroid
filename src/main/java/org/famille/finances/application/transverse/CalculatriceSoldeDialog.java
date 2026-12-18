package org.famille.finances.application.transverse;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.famille.finances.application.transverse.OutilsJfx;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;
import java.util.Optional;

public class CalculatriceSoldeDialog extends Stage {

    private final TextField affichage = new TextField("0.00");
    private final Label etatOperation = new Label("");
    private BigDecimal total = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    private String operateurEnAttente = null;
    private boolean nouvelleSaisie = true;

    public CalculatriceSoldeDialog(final Window proprietaire, final BigDecimal soldeInitial) {
        setTitle("Calculatrice solde (+/-)");
        initModality(Modality.NONE);
        if (proprietaire != null) {
            initOwner(proprietaire);
        }

        if (soldeInitial != null) {
            this.total = soldeInitial.setScale(2, RoundingMode.HALF_UP);
            affichage.setText(formater(this.total));
            nouvelleSaisie = true;
        }

        affichage.setAlignment(Pos.CENTER_RIGHT);
        affichage.setEditable(false);
        affichage.setFocusTraversable(false);
        affichage.setPromptText("0.00");
        affichage.setStyle("-fx-font-size: 16px; -fx-font-weight: bold;");

        affichage.setOnMouseClicked(e -> nouvelleSaisie = false);

        etatOperation.setStyle("-fx-text-fill: #666666; -fx-font-size: 11px;");

        final GridPane clavier = construireClavier();

        final Button btnColler = new Button("Coller");
        btnColler.setFocusTraversable(false);
        btnColler.setOnAction(e -> collerDepuisPressePapier());

        final Button btnCopier = new Button("Copier");
        btnCopier.setFocusTraversable(false);
        btnCopier.setOnAction(e -> copierDansPressePapier());

        final HBox actionsPressePapier = new HBox(OutilsJfx.SPACING, btnColler, btnCopier);
        actionsPressePapier.setAlignment(Pos.CENTER_RIGHT);

        final VBox racine =
                new VBox(OutilsJfx.SPACING, etatOperation, affichage, clavier, actionsPressePapier);
        racine.setPadding(new Insets(OutilsJfx.TOP_RIGHT_BOTTOM_LEFT));

        final Scene scene = new Scene(racine, 270, 320);
        installerRaccourcisClavier(scene);
        setScene(scene);
    }

    private static Optional<BigDecimal> analyserMontant(final String brut) {
        if (brut == null || brut.isBlank()) {
            return Optional.empty();
        }
        try {
            final String nettoye = brut.replaceAll("[\\s\\u00A0€$]", "").replace(',', '.').trim();
            return Optional.of(new BigDecimal(nettoye).setScale(2, RoundingMode.HALF_UP));
        } catch (final NumberFormatException _) {
            return Optional.empty();
        }
    }

    private static String formater(final BigDecimal montant) {
        return String.format(Locale.ROOT, "%.2f", montant.setScale(2, RoundingMode.HALF_UP));
    }

    private GridPane construireClavier() {
        final GridPane grille = new GridPane();
        grille.setHgap(OutilsJfx.SPACING);
        grille.setVgap(OutilsJfx.SPACING);

        final String[][] touches =
                {{"7", "8", "9", "+"}, {"4", "5", "6", "-"}, {"1", "2", "3", "="},
                        {"C", "0", ".", "±"}};

        for (int ligne = 0; ligne < touches.length; ligne++) {
            for (int col = 0; col < touches[ligne].length; col++) {
                final String libelle = touches[ligne][col];
                final Button btn = new Button(libelle);
                btn.setFocusTraversable(false);
                btn.setMaxWidth(Double.MAX_VALUE);
                btn.setMaxHeight(Double.MAX_VALUE);
                btn.setPrefHeight(40);
                btn.setOnAction(e -> traiterTouche(libelle));
                grille.add(btn, col, ligne);
            }
        }
        return grille;
    }

    private void installerRaccourcisClavier(final Scene scene) {
        scene.addEventFilter(KeyEvent.KEY_TYPED, event -> {
            if (!event.isShortcutDown()) {
                event.consume();
            }
        });
        scene.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            final KeyCode code = event.getCode();

            if (event.isShortcutDown()) {
                if (code == KeyCode.C) {
                    event.consume();
                    copierDansPressePapier();
                } else if (code == KeyCode.V) {
                    event.consume();
                    collerDepuisPressePapier();
                }
                return;
            }

            if (code == KeyCode.ESCAPE) {
                event.consume();
                close();
                return;
            }
            if (code == KeyCode.ENTER || code == KeyCode.EQUALS) {
                event.consume();
                traiterTouche("=");
                return;
            }
            if (code == KeyCode.ADD || "+".equals(event.getText())) {
                event.consume();
                traiterTouche("+");
                return;
            }
            if (code == KeyCode.SUBTRACT || "-".equals(event.getText())) {
                event.consume();
                traiterTouche("-");
                return;
            }
            if (code == KeyCode.BACK_SPACE) {
                event.consume();
                effacerDernierCaractere();
                return;
            }
            final String texte = event.getText();
            if (texte != null && texte.matches("[0-9.,]")) {
                event.consume();
                traiterTouche(".".equals(texte) || ",".equals(texte) ? "." : texte);
            }
        });
    }

    private void effacerDernierCaractere() {
        final String courant = affichage.getText();
        if (courant == null || courant.length() <= 1 || "0.00".equals(courant)) {
            affichage.setText("0.00");
            nouvelleSaisie = true;
            return;
        }
        affichage.setText(courant.substring(0, courant.length() - 1));
        nouvelleSaisie = false;
    }

    private void traiterTouche(final String touche) {
        switch (touche) {
            case "C" -> {
                total = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
                operateurEnAttente = null;
                nouvelleSaisie = true;
                etatOperation.setText("");
                affichage.setText(formater(total));
            }
            case "±" -> {
                final BigDecimal courant = lireAffichage().negate();
                affichage.setText(formater(courant));
                nouvelleSaisie = false;
            }
            case "+", "-" -> {
                validerOperationEnCours();
                operateurEnAttente = touche;
                nouvelleSaisie = true;
                etatOperation.setText(formater(total) + " " + touche);
            }
            case "=" -> {
                validerOperationEnCours();
                operateurEnAttente = null;
                nouvelleSaisie = true;
                etatOperation.setText("");
                affichage.setText(formater(total));
            }
            case "." -> {
                if (nouvelleSaisie) {
                    affichage.setText("0.");
                    nouvelleSaisie = false;
                } else if (!affichage.getText().contains(".")) {
                    affichage.setText(affichage.getText() + ".");
                }
            }
            default -> {
                if (nouvelleSaisie || "0.00".equals(affichage.getText())) {
                    affichage.setText(touche);
                    nouvelleSaisie = false;
                } else {
                    affichage.setText(affichage.getText() + touche);
                }
            }
        }
    }

    private void validerOperationEnCours() {
        final BigDecimal valeur = lireAffichage();
        if (operateurEnAttente == null) {
            total = valeur;
        } else if ("+".equals(operateurEnAttente)) {
            total = total.add(valeur);
        } else if ("-".equals(operateurEnAttente)) {
            total = total.subtract(valeur);
        }
        total = total.setScale(2, RoundingMode.HALF_UP);
        affichage.setText(formater(total));
    }

    private BigDecimal lireAffichage() {
        return analyserMontant(affichage.getText()).orElse(
                BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
    }

    private void collerDepuisPressePapier() {
        final Clipboard clipboard = Clipboard.getSystemClipboard();
        if (!clipboard.hasString()) {
            return;
        }
        analyserMontant(clipboard.getString()).ifPresent(montant -> {
            affichage.setText(formater(montant));
            nouvelleSaisie = false;
        });
    }

    private void copierDansPressePapier() {
        final ClipboardContent contenu = new ClipboardContent();
        contenu.putString(formater(lireAffichage()));
        Clipboard.getSystemClipboard().setContent(contenu);
    }
}