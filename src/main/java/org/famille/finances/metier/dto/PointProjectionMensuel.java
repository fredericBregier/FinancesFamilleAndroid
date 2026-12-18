package org.famille.finances.metier.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;

public record PointProjectionMensuel(long compteId, String nomCompte, YearMonth mois,
                                     LocalDate datePremierDuMois, BigDecimal soldeDebutMois) {
    public PointProjectionMensuel(final long compteId, final String nomCompte, final YearMonth mois,
                                  final BigDecimal soldeDebutMois) {
        this(compteId, nomCompte, mois, mois.atDay(1), soldeDebutMois);
    }
}
