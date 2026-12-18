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
}
