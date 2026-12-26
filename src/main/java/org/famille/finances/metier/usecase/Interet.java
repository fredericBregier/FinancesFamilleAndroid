package org.famille.finances.metier.usecase;

import org.famille.finances.metier.dto.Compte;
import org.famille.finances.metier.outils.GestionEuros;

import java.math.BigDecimal;
import java.math.MathContext;
import java.time.LocalDate;

public class Interet {
    public static final int PREMIERE_QUINZAINE = 1;
    public static final int DEUXIEME_QUINZAINE = 16;
    private static final BigDecimal CENT = BigDecimal.valueOf(100);
    private static final BigDecimal QUINZAINES_PAR_AN = BigDecimal.valueOf(24);

    public BigDecimal calculInteretQuinzaine(final Compte compte, final BigDecimal enCours,
                                             final LocalDate date) {
        final BigDecimal taux = compte.tauxInteret(date);
        return calculerInteretsQuinzaine(enCours, taux);
    }

    private BigDecimal calculerInteretsQuinzaine(final BigDecimal soldeQuinzaine,
                                                 final BigDecimal tauxAnnuelPourcent) {
        if (soldeQuinzaine == null || tauxAnnuelPourcent == null) {
            return BigDecimal.ZERO.setScale(GestionEuros.SCALE_EUROS, GestionEuros.ROUNDING);
        }
        if (soldeQuinzaine.compareTo(BigDecimal.ZERO) == 0 ||
                tauxAnnuelPourcent.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO.setScale(GestionEuros.SCALE_EUROS, GestionEuros.ROUNDING);
        }

        final BigDecimal base = soldeQuinzaine.abs();
        // solde * (tauxAnnuel / 100) / 24
        // MathContext.DECIMAL128 évite les erreurs de division non exacte en cours de calcul
        final BigDecimal interetsBruts = base.multiply(tauxAnnuelPourcent, MathContext.DECIMAL128)
                .divide(QUINZAINES_PAR_AN, MathContext.DECIMAL128)
                .divide(CENT, MathContext.DECIMAL128);

        final BigDecimal arrondi =
                interetsBruts.setScale(GestionEuros.SCALE_EUROS, GestionEuros.ROUNDING);
        return soldeQuinzaine.signum() < 0 ? arrondi.negate() : arrondi;
    }

}
