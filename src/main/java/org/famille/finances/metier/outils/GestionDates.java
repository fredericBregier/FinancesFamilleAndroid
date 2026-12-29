package org.famille.finances.metier.outils;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public final class GestionDates {
    public static final Locale LOCALE_FR = Locale.FRANCE;
    public static final DateTimeFormatter FORMAT_DATE_TIRET =
            DateTimeFormatter.ofPattern("dd-MM-yyyy", Locale.FRANCE);
    public static final DateTimeFormatter FORMAT_DATE_SLASH =
            DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.FRANCE);
    public static final DateTimeFormatter FORMAT_MOIS_ANNEE_TEXTE =
            DateTimeFormatter.ofPattern("MMMM yyyy", Locale.FRENCH);
    public static final DateTimeFormatter FORMAT_MOIS_COURT =
            DateTimeFormatter.ofPattern("MM/yy", Locale.FRENCH);

    private GestionDates() {
    }

    public static String formaterDate(final LocalDate date) {
        if (date == null) {
            return "";
        }
        return date.format(FORMAT_DATE_TIRET);
    }

    public static String formaterMoisCourt(final LocalDate date) {
        if (date == null) {
            return "";
        }
        return date.format(FORMAT_MOIS_COURT);
    }

    public static String formaterMoisAnnee(final YearMonth mois) {
        if (mois == null) {
            return "";
        }
        return mois.format(FORMAT_MOIS_ANNEE_TEXTE);
    }

    public static String formaterMoisCourt(final YearMonth mois) {
        if (mois == null) {
            return "";
        }
        return mois.format(FORMAT_MOIS_COURT);
    }
}
