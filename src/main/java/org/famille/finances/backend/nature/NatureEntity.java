package org.famille.finances.backend.nature;

import org.famille.finances.metier.dto.Nature;

public final class NatureEntity {
    private long id;
    private String libelle;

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

    public Nature toDto() {
        return new Nature(id, libelle);
    }
}