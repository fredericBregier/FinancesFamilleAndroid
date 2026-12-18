package org.famille.finances.backend.compte;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import org.famille.finances.metier.outils.GestionEuros;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(indexes = {@Index(name = "idx_taux_idcompte_date", columnList = "idcompte, dateTaux")})
public class TauxEntity {
    @Id
    @GeneratedValue
    long id;
    @Column(name = "idcompte", nullable = false, columnDefinition = "BIGINT REFERENCES " +
            "CompteEntity(id) ON DELETE CASCADE")
    long idCompte;
    @Column(nullable = false)
    LocalDate dateTaux;
    @Column(nullable = false)
    BigDecimal taux;

    public long getIdCompte() {
        return idCompte;
    }

    public TauxEntity setIdCompte(final long idCompte) {
        this.idCompte = idCompte;
        return this;
    }

    public long getId() {
        return id;
    }

    public TauxEntity setId(final long id) {
        this.id = id;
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
        this.taux = GestionEuros.arrondirEuros(taux);
        return this;
    }
}
