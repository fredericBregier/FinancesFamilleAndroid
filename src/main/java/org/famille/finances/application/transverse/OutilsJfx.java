package org.famille.finances.application.transverse;

import javafx.scene.control.Alert;
import javafx.scene.control.TextFormatter;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.regex.Pattern;

public class OutilsJfx {
    public static final long ID_EMPTY = -1;
    public static final int SPACING = 10;
    public static final int TOP_RIGHT_BOTTOM_LEFT = 15;
    public static final int GRID_GAP = 15;
    public static final int PREF_WIDTH_COL_SMALL = 70;
    public static final int PREF_WIDTH_COL = 100;
    public static final int PREF_WIDTH = 220;
    public static final int WINDOWS_WIDTH = 950;
    public static final int WINDOWS_HEIGHT = 600;
    public static final String BOUTON_STYLE =
            "-fx-background-color: #34495e; -fx-text-fill: white; -fx-font-size: 13px; " +
                    "-fx-alignment: CENTER_LEFT; -fx-padding: 10px;";
    public static final String FX_FONT_STYLE_TITLE =
            "-fx-font-size: 18px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;";
    public static final String FX_ALIGNMENT_MONTANT = "-fx-alignment: CENTER-RIGHT;";
    public static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    public static final DateTimeFormatter FORMAT_MOIS_ANNEE =
            DateTimeFormatter.ofPattern("MM-yyyy");
    public static final String FX_STYLE_PEREQUATION =
            "-fx-alignment: CENTER-RIGHT; -fx-text-fill: black; -fx-font-weight: bold;";
    public static final String FX_STYLE_DEPENSE =
            "-fx-alignment: CENTER-RIGHT; -fx-text-fill: red;";
    public static final String FX_STYLE_INTERET =
            "-fx-alignment: CENTER-RIGHT; -fx-text-fill: green;";
    public static final String FX_STYLE_DEPENSE_VIREMENT =
            "-fx-alignment: CENTER-RIGHT; -fx-text-fill: red; -fx-font-weight: bold;";
    public static final String FX_STYLE_DEFAULT_RECETTE =
            "-fx-alignment: CENTER-RIGHT;  -fx-text-fill: blue;";
    public static final String FX_STYLE_RECETTE_VIREMENT =
            "-fx-alignment: CENTER-RIGHT;  -fx-text-fill: blue; -fx-font-weight: bold;";
    public static final String FX_FONT_MOIS = "-fx-font-size: 16px; -fx-font-weight: bold;";
    public static final int PREF_HEIGHT = 115;
    private static final Pattern CHIFFRE_VIRGULE_OU_POINT_2_DECIMALES =
            Pattern.compile("^\\d*([.,]?\\d{0,2})?$");
    static DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.FRANCE);
    static DecimalFormat decimalFormat = new DecimalFormat("#,##0.00 €", symbols);

    static {
        symbols.setDecimalSeparator(',');
        symbols.setGroupingSeparator(' ');
    }

    private OutilsJfx() {
        /* This utility class should not be instantiated */
    }

    public static void showAlert(final String title, final String message) {
        final Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    public static TextFormatter<TextFormatter.Change> transformateurMontant() {
        return new TextFormatter<>(change -> {
            final String newText = change.getControlNewText();
            // Autorise les chiffres, un seul point ou une seule virgule, et max 2 décimales après
            if (CHIFFRE_VIRGULE_OU_POINT_2_DECIMALES.matcher(newText).matches()) {
                return change;
            }
            return null;
        });
    }

    public static DecimalFormat decimalFormat() {
        return decimalFormat;
    }

}
