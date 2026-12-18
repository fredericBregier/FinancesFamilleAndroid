package org.famille.finances.backend.perequation;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import org.famille.finances.metier.dto.TypeTransaction;
import org.famille.finances.metier.outils.GestionEuros;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(indexes = {
        @Index(name = "idx_perequations_idcompte_type_date", columnList = "idcompte, type, date")})
public class PerequationEntity {
    @Id
    @GeneratedValue
    long id;
    @Column(name = "idcompte", nullable = false, columnDefinition = "BIGINT REFERENCES " +
            "CompteEntity(id) ON DELETE CASCADE")
    long idCompte;
    @Column(nullable = false)
    LocalDate date;
    @Column(nullable = false)
    BigDecimal montantReel;
    String libelle;
    @Column(nullable = false)
    TypeTransaction type;
    boolean isAutomatique;

    public long getId() {
        return id;
    }

    public PerequationEntity setId(final long id) {
        this.id = id;
        return this;
    }

    public long getIdCompte() {
        return idCompte;
    }

    public PerequationEntity setIdCompte(final long idCompte) {
        this.idCompte = idCompte;
        return this;
    }

    public LocalDate getDate() {
        return date;
    }

    public PerequationEntity setDate(final LocalDate date) {
        this.date = date;
        return this;
    }

    public BigDecimal getMontantReel() {
        return montantReel;
    }

    public PerequationEntity setMontantReel(final BigDecimal montantReel) {
        this.montantReel = GestionEuros.arrondirEuros(montantReel);
        return this;
    }

    public TypeTransaction getType() {
        return type;
    }

    public PerequationEntity setType(final TypeTransaction type) {
        this.type = type;
        return this;
    }

    public String getLibelle() {
        return libelle;
    }

    public PerequationEntity setLibelle(final String libelle) {
        this.libelle = libelle;
        return this;
    }

    public boolean isAutomatique() {
        return isAutomatique;
    }

    public PerequationEntity setAutomatique(final boolean automatique) {
        isAutomatique = automatique;
        return this;
    }
}
