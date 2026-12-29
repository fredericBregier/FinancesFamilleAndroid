package org.famille.finances.metier.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ResumeAnnuelCompte(long compteId, LocalDate dateReference, BigDecimal delta,
                                 BigDecimal recettes, BigDecimal depenses) {
}
