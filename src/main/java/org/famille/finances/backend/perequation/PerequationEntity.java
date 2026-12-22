package org.famille.finances.backend.perequation;

import org.famille.finances.metier.dto.TypeTransaction;
import org.famille.finances.metier.outils.GestionEuros;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

public final class PerequationEntity {
    private long id;
    private long idCompte;
    private LocalDate date;
    private BigDecimal montantReel;
    private String libelle;
    private TypeTransaction type;
    private boolean automatique;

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
        this.montantReel =
                montantReel == null ? BigDecimal.ZERO : GestionEuros.arrondirEuros(montantReel);
        return this;
    }

    public String getLibelle() {
        return libelle;
    }

    public PerequationEntity setLibelle(final String libelle) {
        this.libelle = libelle;
        return this;
    }

    public TypeTransaction getType() {
        return type;
    }

    public PerequationEntity setType(final TypeTransaction type) {
        this.type = type;
        return this;
    }

    public boolean isAutomatique() {
        return automatique;
    }

    public PerequationEntity setAutomatique(final boolean automatique) {
        this.automatique = automatique;
        return this;
    }

    public BigDecimal montantReelOuZero() {
        return Objects.requireNonNullElse(montantReel, BigDecimal.ZERO);
    }
}