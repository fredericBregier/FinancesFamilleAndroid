package org.famille.finances.backend.nature;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;

@Entity
public class NatureEntity {
    @Id
    @GeneratedValue
    long id;
    @Column(nullable = false)
    String libelle;

    public long getId() {
        return id;
    }

    public NatureEntity setId(final long id) {
        this.id = id;
        return this;
    }

    public String getLibelle() {
        return libelle;
    }

    public NatureEntity setLibelle(final String libelle) {
        this.libelle = libelle;
        return this;
    }
}
