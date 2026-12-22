package org.famille.finances.backend.operation;

import org.famille.finances.metier.dto.Operation;
import org.famille.finances.metier.dto.TypeFrequence;
import org.famille.finances.metier.dto.TypeTransaction;
import org.famille.finances.metier.outils.GestionEuros;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public final class OperationEntity {
    private long id;
    private long idCompte;
    private long idNature;
    private String label;
    private BigDecimal montant;
    private TypeTransaction typeTransaction;
    private TypeFrequence typeFrequence;
    private int frequence;
    private LocalDate debut;
    private LocalDate fin;
    private UUID virement;

    public long getId() {
        return id;
    }

    public OperationEntity setId(final long id) {
        this.id = id;
        return this;
    }

    public long getIdCompte() {
        return idCompte;
    }

    public OperationEntity setIdCompte(final long idCompte) {
        this.idCompte = idCompte;
        return this;
    }

    public long getIdNature() {
        return idNature;
    }

    public OperationEntity setIdNature(final long idNature) {
        this.idNature = idNature;
        return this;
    }

    public String getLabel() {
        return label;
    }

    public OperationEntity setLabel(final String label) {
        this.label = label;
        return this;
    }

    public BigDecimal getMontant() {
        return montant;
    }

    public OperationEntity setMontant(final BigDecimal montant) {
        this.montant = montant == null ? BigDecimal.ZERO : GestionEuros.arrondirEuros(montant);
        return this;
    }

    public TypeTransaction getTypeTransaction() {
        return typeTransaction;
    }

    public OperationEntity setTypeTransaction(final TypeTransaction typeTransaction) {
        this.typeTransaction = typeTransaction;
        return this;
    }

    public TypeFrequence getTypeFrequence() {
        return typeFrequence;
    }

    public OperationEntity setTypeFrequence(final TypeFrequence typeFrequence) {
        this.typeFrequence = typeFrequence;
        return this;
    }

    public int getFrequence() {
        return frequence;
    }

    public OperationEntity setFrequence(final int frequence) {
        this.frequence = frequence;
        return this;
    }

    public LocalDate getDebut() {
        return debut;
    }

    public OperationEntity setDebut(final LocalDate debut) {
        this.debut = debut;
        return this;
    }

    public LocalDate getFin() {
        return fin;
    }

    public OperationEntity setFin(final LocalDate fin) {
        this.fin = fin;
        return this;
    }

    public UUID getVirement() {
        return virement;
    }

    public OperationEntity setVirement(final UUID virement) {
        this.virement = virement;
        return this;
    }

    public Operation toDto() {
        return new Operation(id, idCompte, idNature, label, montant, typeTransaction, typeFrequence,
                frequence, debut, fin, virement);
    }
}