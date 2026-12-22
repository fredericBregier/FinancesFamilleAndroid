package org.famille.finances.configuration;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.regex.Pattern;

public final class OutilsFinances {
    public static final long ID_EMPTY = -1L;
    public static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    public static final DateTimeFormatter FORMAT_MOIS_ANNEE =
            DateTimeFormatter.ofPattern("MM-yyyy");
    public static final Pattern CHIFFRE_VIRGULE_OU_POINT_2_DECIMALES =
            Pattern.compile("^\\d*([.,]?\\d{0,2})?$");

    private static final DecimalFormatSymbols SYMBOLS = createFranceSymbols();

    private OutilsFinances() {
        /* Classe utilitaire : non instanciable */
    }

    private static DecimalFormatSymbols createFranceSymbols() {
        final DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.FRANCE);
        symbols.setDecimalSeparator(',');
        symbols.setGroupingSeparator(' ');
        return symbols;
    }

    public static DecimalFormat decimalFormat() {
        return new DecimalFormat("#,##0.00 €", SYMBOLS);
    }
}