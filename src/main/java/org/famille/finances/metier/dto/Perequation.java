package org.famille.finances.metier.dto;

import static org.famille.finances.configuration.ConfigurationFinancesService.ID_INTERETS_OPERATION;
import static org.famille.finances.configuration.ConfigurationFinancesService.ID_PEREQUATION_OPERATION;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * @param id          id technique
 * @param idCompte    id technique du compte
 * @param date        date de la Perequation (manuel ou automatique)
 * @param montantReel montant du solde
 */
public record Perequation(long id, long idCompte, LocalDate date, BigDecimal montantReel,
                          String libelle, TypeTransaction type, boolean isAutomatique) {
    public OperationAffichage transformePerequation() {
        return new OperationAffichage(id, idCompte, ID_PEREQUATION_OPERATION, libelle, montantReel,
                type, date, isAutomatique);
    }

    public OperationAffichage transformeInteret() {
        return new OperationAffichage(id, idCompte, ID_INTERETS_OPERATION, libelle, montantReel,
                type, date, true);
    }
}
