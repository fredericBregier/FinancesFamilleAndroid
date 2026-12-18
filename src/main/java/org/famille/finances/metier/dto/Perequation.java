package org.famille.finances.metier.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.famille.finances.configuration.ConfigurationFinancesService.ID_INTERETS_OPERATION;
import static org.famille.finances.configuration.ConfigurationFinancesService.ID_PEREQUATION_OPERATION;

/**
 * @param id           id technique
 * @param id_compte    id technique du compte
 * @param date         date de la Perequation (manuel ou automatique)
 * @param montant_reel montant du solde
 */
public record Perequation(long id, long id_compte, LocalDate date, BigDecimal montant_reel,
                          String libelle, TypeTransaction type, boolean isAutomatique) {
    public OperationAffichage transformePerequation() {
        return new OperationAffichage(id, id_compte, ID_PEREQUATION_OPERATION, libelle,
                montant_reel, type, date, isAutomatique);
    }

    public OperationAffichage transformeInteret() {
        return new OperationAffichage(id, id_compte, ID_INTERETS_OPERATION, libelle, montant_reel,
                type, date, true);
    }
}
