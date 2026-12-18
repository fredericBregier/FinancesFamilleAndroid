package org.famille.finances.metier.dto;

import org.famille.finances.metier.outils.GestionEuros;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ResumeAnnuelCompte(
        long compteId,
        LocalDate dateReference,
        BigDecimal delta,
        BigDecimal recettes,
        BigDecimal depenses
) {
    public static ResumeAnnuelCompte vide(final long compteId, final LocalDate dateReference) {
        return new ResumeAnnuelCompte(
                compteId,
                dateReference,
                GestionEuros.arrondirEuros(BigDecimal.ZERO),
                GestionEuros.arrondirEuros(BigDecimal.ZERO),
                GestionEuros.arrondirEuros(BigDecimal.ZERO)
        );
    }
}
