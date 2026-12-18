package org.famille.finances.metier.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
import java.util.TreeMap;

import static org.famille.finances.metier.outils.GestionEuros.arrondirEuros;

/**
 * @param id              id technique du compte
 * @param nom             nom du compte
 * @param balance_initial balance initiale à l'ouverture du compte
 * @param type            type de compte
 * @param taux_interets   la map triée par date des taux d'intérêts à appliquer si besoin
 */
public record Compte(long id, String nom, BigDecimal balance_initial, LocalDate dateDebut,
                     TypeCompte type, TreeMap<LocalDate, TauxInteret> taux_interets) {
    public BigDecimal tauxInteret(final LocalDate date) {
        final Map.Entry<LocalDate, TauxInteret> entree = taux_interets.floorEntry(date);
        return entree == null ? arrondirEuros(BigDecimal.ZERO) : entree.getValue().taux();
    }
}
