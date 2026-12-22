package org.famille.finances.backend.compte;

import org.famille.finances.metier.dto.Compte;
import org.famille.finances.metier.dto.TauxInteret;
import org.famille.finances.metier.dto.TypeCompte;
import org.famille.finances.metier.outils.GestionEuros;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;
import java.util.TreeMap;

public final class CompteEntity {
    private long id;
    private String nom;
    private BigDecimal balanceInitial;
    private LocalDate dateDebut;
    private TypeCompte type;

    public long getId() {
        return id;
    }

    public CompteEntity setId(final long id) {
        this.id = id;
        return this;
    }

    public String getNom() {
        return nom;
    }

    public CompteEntity setNom(final String nom) {
        this.nom = nom;
        return this;
    }

    public BigDecimal getBalanceInitial() {
        return balanceInitial;
    }

    public CompteEntity setBalanceInitial(final BigDecimal balanceInitial) {
        this.balanceInitial = balanceInitial == null ? BigDecimal.ZERO :
                GestionEuros.arrondirEuros(balanceInitial);
        return this;
    }

    public LocalDate getDateDebut() {
        return dateDebut;
    }

    public CompteEntity setDateDebut(final LocalDate dateDebut) {
        this.dateDebut = dateDebut;
        return this;
    }

    public TypeCompte getType() {
        return type;
    }

    public CompteEntity setType(final TypeCompte type) {
        this.type = type;
        return this;
    }

    public Compte toDto(final TreeMap<LocalDate, TauxInteret> tauxMap) {
        return new Compte(id, nom, Objects.requireNonNullElse(balanceInitial, BigDecimal.ZERO),
                dateDebut, type, tauxMap);
    }
}