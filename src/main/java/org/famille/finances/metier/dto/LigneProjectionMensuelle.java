package org.famille.finances.metier.dto;

import org.famille.finances.metier.outils.GestionEuros;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.Map;

public record LigneProjectionMensuelle(YearMonth mois, Map<Long, BigDecimal> soldesParCompte,
                                       BigDecimal soldeGlobal) {
    public BigDecimal soldePourCompte(final Long compteId) {
        return soldesParCompte.getOrDefault(compteId, GestionEuros.arrondirEuros(BigDecimal.ZERO));
    }
}
