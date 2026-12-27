package org.famille.finances.metier.outils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

public interface GestionEuros {
    int SCALE_EUROS = 2;
    RoundingMode ROUNDING = RoundingMode.HALF_UP;

    static BigDecimal arrondirEuros(final BigDecimal valeur) {
        return Objects.requireNonNullElse(valeur, BigDecimal.ZERO).setScale(SCALE_EUROS, ROUNDING);
    }

    static BigDecimal depuisDoubleString(final String valeur) {
        return GestionEuros.depuisDouble(Double.parseDouble(valeur.trim().replace(',', '.')));
    }

    static BigDecimal depuisDouble(final double valeur) {
        return BigDecimal.valueOf(valeur).setScale(SCALE_EUROS, ROUNDING);
    }

    static String formaterGroupesMilliers(final BigDecimal valeur) {
        final BigDecimal v = Objects.requireNonNullElse(valeur, BigDecimal.ZERO);
        final String plain = v.toPlainString();
        final String[] parts = plain.split("\\.", 2);
        final String rawInt = parts[0];
        final boolean neg = rawInt.startsWith("-");
        final String digits = neg ? rawInt.substring(1) : rawInt;
        final StringBuilder grouped = new StringBuilder();
        for (int i = 0; i < digits.length(); i++) {
            if (i > 0 && (digits.length() - i) % 3 == 0) {
                grouped.append(' ');
            }
            grouped.append(digits.charAt(i));
        }
        final String sign = neg ? "-" : "";
        if (parts.length > 1) {
            return sign + grouped + "." + parts[1];
        }
        return sign + grouped;
    }

    static String formaterMontant(final BigDecimal valeur) {
        return formaterGroupesMilliers(arrondirEuros(valeur));
    }

    static String formaterEuros(final BigDecimal valeur) {
        return formaterMontant(valeur) + " €";
    }

    static String formaterMontantSansArrondi(final BigDecimal valeur) {
        return formaterGroupesMilliers(valeur);
    }

    static String formaterEurosSansArrondi(final BigDecimal valeur) {
        return formaterMontantSansArrondi(valeur) + " €";
    }
}
