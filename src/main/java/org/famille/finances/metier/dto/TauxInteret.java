package org.famille.finances.metier.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record TauxInteret(long id, long idCompte, LocalDate dateTaux, BigDecimal taux) {
}
