package org.famille.finances.backend.operation;

import io.quarkus.hibernate.orm.panache.PanacheRepository;
import io.quarkus.panache.common.Sort;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import org.famille.finances.metier.dto.Operation;
import org.famille.finances.metier.dto.TypeFrequence;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@ApplicationScoped
public class OperationRepository implements PanacheRepository<OperationEntity> {
    private static final String DEBUT_FIELD = "debut";
    private static final String TYPE_TRANSACTION_FIELD = "typeTransaction";

    @Transactional
    public List<Operation> listerOperationsPourNature(final long idNature,
                                                      final LocalDate debutIntervalle,
                                                      final LocalDate finIntervalle) {
        /*
         * operation: idNature == nature
         * - UNIQUE : debutIntervalle <= debut < finIntervalle
         * - Autre :
         *    - debut et fin valides (non null) : not (debut >= finIntervalle ou fin <
         *    debutIntervalle)
         *    - debut valide mais pas fin (null) : not (debut >= finIntervalle)
         *
         *  (debutIntervalle <= debut AND finIntervalle > debut AND typeFrequence = ?) OR
         *  (debut < finIntervalle AND (fin >= debutIntervalle OR fin is null) AND
         *  typeFrequence != ?)
         */
        final List<OperationEntity> liste = list("""
                        idNature = ?1 AND (
                            (debut >= ?2 AND debut < ?3 AND typeFrequence = ?4)
                         OR (debut < ?5 AND (fin >= ?6 OR fin is null) AND typeFrequence != ?7)
                        )
                        """, Sort.ascending(DEBUT_FIELD, TYPE_TRANSACTION_FIELD), idNature,
                debutIntervalle,
                finIntervalle, TypeFrequence.UNIQUE, finIntervalle, debutIntervalle,
                TypeFrequence.UNIQUE);

        return liste.stream()
                .map(o -> new Operation(o.id, o.idCompte, o.idNature, o.label, o.montant,
                        o.typeTransaction, o.typeFrequence, o.frequence, o.debut, o.fin,
                        o.virement)).toList();
    }

    @Transactional
    public List<Operation> listerOperationsPourNature(final long idNature) {
        /*
         * operation: idNature == nature
         * - UNIQUE
         */
        final List<OperationEntity> liste = list("""
                idNature = ?1
                """, Sort.ascending(DEBUT_FIELD, TYPE_TRANSACTION_FIELD), idNature);

        return liste.stream()
                .map(o -> new Operation(o.id, o.idCompte, o.idNature, o.label, o.montant,
                        o.typeTransaction, o.typeFrequence, o.frequence, o.debut, o.fin,
                        o.virement)).toList();
    }

    @Transactional
    public List<Operation> recupererOperationsADate(final long idCompte, final LocalDate date) {
        /*
         * operation: id_compte == idCompte
         * - UNIQUE : date == debut
         * - Autre :
         *    - debut et fin valides (non null) : not (debut > date ou fin <
         *    date)
         *    - debut valide mais pas fin (null) : not (debut > date)
         *
         *  (date == debut AND typeFrequence = ?) OR
         *  (debut <= date AND (fin >= date OR fin is null) AND
         *  typeFrequence != ?)
         */
        final List<OperationEntity> liste = list("""
                        idCompte = ?1 AND (
                            (debut = ?2 AND typeFrequence = ?3) OR
                            (debut <= ?4 AND (fin >= ?5 OR fin is null) AND typeFrequence != ?6)
                        )
                        """, Sort.ascending(DEBUT_FIELD, TYPE_TRANSACTION_FIELD), idCompte, date,
                TypeFrequence.UNIQUE, date, date, TypeFrequence.UNIQUE);

        return liste.stream()
                .map(o -> new Operation(o.id, o.idCompte, o.idNature, o.label, o.montant,
                        o.typeTransaction, o.typeFrequence, o.frequence, o.debut, o.fin,
                        o.virement)).filter(o2 -> o2.activeACetteDate(date)).toList();
    }

    @Transactional
    public Operation creerOperation(final Operation operation) {
        final OperationEntity operationEntity = new OperationEntity();
        operationEntity.setIdCompte(operation.id_compte()).setIdNature(operation.id_nature())
                .setLabel(operation.label()).setMontant(operation.montant())
                .setTypeTransaction(operation.typeTransaction())
                .setTypeFrequence(operation.typeFrequence()).setFrequence(operation.frequence())
                .setDebut(operation.debut()).setFin(operation.fin())
                .setVirement(operation.virement());
        persist(operationEntity);
        return new Operation(operationEntity.getId(), operationEntity.getIdCompte(),
                operationEntity.getIdNature(), operationEntity.getLabel(),
                operationEntity.getMontant(), operationEntity.getTypeTransaction(),
                operationEntity.getTypeFrequence(), operationEntity.getFrequence(),
                operationEntity.getDebut(), operationEntity.getFin(),
                operationEntity.getVirement());
    }

    @Transactional
    public void updateOperation(final Operation operation) {
        final OperationEntity operationEntity =
                findByIdOptional(operation.id()).orElseThrow().setIdCompte(operation.id_compte())
                        .setIdNature(operation.id_nature()).setLabel(operation.label())
                        .setMontant(operation.montant())
                        .setTypeTransaction(operation.typeTransaction())
                        .setTypeFrequence(operation.typeFrequence())
                        .setFrequence(operation.frequence()).setDebut(operation.debut())
                        .setFin(operation.fin()).setVirement(operation.virement());
        persist(operationEntity);
    }

    @Transactional
    public List<Operation> recupereVirement(final UUID virement) {
        final List<OperationEntity> liste =
                list("virement", Sort.ascending(TYPE_TRANSACTION_FIELD), virement);
        return liste.stream()
                .map(o -> new Operation(o.id, o.idCompte, o.idNature, o.label, o.montant,
                        o.typeTransaction, o.typeFrequence, o.frequence, o.debut, o.fin,
                        o.virement)).toList();
    }

    @Transactional
    public void removeOperations(final long compteid) {
        delete("idCompte = ?", compteid);
    }

    @Transactional
    public void removeOperationsByNature(final long natureid) {
        delete("idNature = ?", natureid);
    }

    @Transactional
    public void removeOperation(final long id) {
        deleteById(id);
    }

}
