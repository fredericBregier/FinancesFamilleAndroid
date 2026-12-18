package org.famille.finances.application.projection;

enum ModePeriode {
    FIN_ANNEE_COURANTE("Jusqu'à fin d'année courante"),
    ANNEE_FUTURE("Année cible"),
    PLURIANNUEL("Pluriannuel (à partir de ce mois)");

    private final String libelle;

    ModePeriode(final String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String toString() {
        return libelle;
    }
}
