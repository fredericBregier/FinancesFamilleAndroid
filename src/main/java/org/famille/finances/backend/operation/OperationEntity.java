package org.famille.finances.backend.operation;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import org.famille.finances.metier.dto.TypeFrequence;
import org.famille.finances.metier.dto.TypeTransaction;
import org.famille.finances.metier.outils.GestionEuros;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(indexes = {@Index(name = "idx_operations_idcompte_debut", columnList = "idcompte, debut"),
        @Index(name = "idx_operations_idnature_debut", columnList = "idnature, debut")})
public class OperationEntity {
    @Id
    @GeneratedValue
    long id;
    @Column(name = "idcompte", nullable = false, columnDefinition = "BIGINT REFERENCES " +
            "CompteEntity(id) ON DELETE CASCADE")
    long idCompte;
    @Column(name = "idnature", nullable = false, columnDefinition = "BIGINT REFERENCES " +
            "NatureEntity(id) ON DELETE CASCADE")
    long idNature;
    String label;
    @Column(nullable = false)
    BigDecimal montant;
    @Column(nullable = false)
    TypeTransaction typeTransaction;
    @Column(nullable = false)
    TypeFrequence typeFrequence;
    int frequence;
    LocalDate debut;
    LocalDate fin;
    UUID virement;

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
        this.montant = GestionEuros.arrondirEuros(montant);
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
}
