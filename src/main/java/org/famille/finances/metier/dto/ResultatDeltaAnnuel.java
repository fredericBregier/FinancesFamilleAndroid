package org.famille.finances.metier.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ResultatDeltaAnnuel(long idCompte, BigDecimal delta,
                                  LocalDate dateDerniereCorrection) {

}
