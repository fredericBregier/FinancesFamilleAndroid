package org.famille.finances.backend.compte;

import org.famille.finances.metier.dto.TauxInteret;

import java.math.BigDecimal;
import java.time.LocalDate;

public final class TauxEntity {
    private long id;
    private long idCompte;
    private LocalDate dateTaux;
    private BigDecimal taux;

    public long getId() {
        return id;
    }

    public TauxEntity setId(final long id) {
        this.id = id;
        return this;
    }

    public long getIdCompte() {
        return idCompte;
    }

    public TauxEntity setIdCompte(final long idCompte) {
        this.idCompte = idCompte;
        return this;
    }

    public LocalDate getDateTaux() {
        return dateTaux;
    }

    public TauxEntity setDateTaux(final LocalDate dateTaux) {
        this.dateTaux = dateTaux;
        return this;
    }

    public BigDecimal getTaux() {
        return taux;
    }

    public TauxEntity setTaux(final BigDecimal taux) {
        this.taux = taux;
        return this;
    }

    public TauxInteret toDto() {
        return new TauxInteret(id, idCompte, dateTaux, taux);
    }
}