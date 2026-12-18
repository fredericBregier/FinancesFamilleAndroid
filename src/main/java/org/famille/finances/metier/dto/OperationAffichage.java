package org.famille.finances.metier.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/**
 * @param id              id technique de l'opération
 * @param id_compte       id technique du compte associé à cette opération
 * @param id_nature       id technique de la id_nature de l'opération (thème)
 * @param label           label de l'opération
 * @param montant         montant de l'opération
 * @param typeTransaction type de la transaction associée à l'opération
 * @param typeFrequence   type de fréquence de l'opération
 * @param date            date de début de l'opération (ou date simple pour la Transaction UNIQUE)
 * @param frequence       intervalle de fréquence (1 = 1 fois chaque x) ; à noter pour
 *                        Péréquation/Intérêts, 1 vaut automatique, 0 sinon
 * @param debut           début de la fréquence (début = date si Unique)
 * @param fin             fin de la fréquence ou null si pas de fin connue
 */
public record OperationAffichage(long id, long id_compte, long id_nature, String label,
                                 BigDecimal montant, TypeTransaction typeTransaction,
                                 TypeFrequence typeFrequence, LocalDate date, int frequence,
                                 LocalDate debut, LocalDate fin, UUID virement) {
    /**
     * Pour une Perequation ou Interets
     */
    public OperationAffichage(final long id, final long id_compte, final long id_nature,
                              final String label, final BigDecimal montant,
                              final TypeTransaction typeTransaction, final LocalDate date,
                              final boolean isAutomatique) {
        this(id, id_compte, id_nature, label, montant, typeTransaction, TypeFrequence.UNIQUE, date,
                isAutomatique ? 1 : 0, date, null, null);
    }

    public Operation transformeOperation() {
        return new Operation(id, id_compte, id_nature, label, montant, typeTransaction,
                typeFrequence, frequence, debut, fin, virement);
    }

    public Perequation transformePerequation() {
        return new Perequation(id, id_compte, date, montant, label, typeTransaction,
                frequence == 1);
    }
}
