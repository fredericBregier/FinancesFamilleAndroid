package org.famille.finances.metier.dto;

import org.famille.finances.metier.outils.GestionEuros;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.Map;
import java.util.Set;

public record LigneProjectionMensuelle(
        YearMonth mois,
        Map<Long, BigDecimal> soldesParCompte,
        BigDecimal soldeGlobal,
        Set<Long> comptesPassageNegatif,
        boolean globalPassageNegatif
) {
    public LigneProjectionMensuelle(final YearMonth mois,
                                    final Map<Long, BigDecimal> soldesParCompte,
                                    final BigDecimal soldeGlobal) {
        this(mois, soldesParCompte, soldeGlobal, Set.of(), false);
    }

    public BigDecimal soldePourCompte(final Long compteId) {
        return soldesParCompte.getOrDefault(compteId, GestionEuros.arrondirEuros(BigDecimal.ZERO));
    }

    public boolean aPassageNegatif(final Long compteId) {
        return comptesPassageNegatif != null && comptesPassageNegatif.contains(compteId);
    }
}
