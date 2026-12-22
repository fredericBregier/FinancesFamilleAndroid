package org.famille.finances.metier.dto;

import static org.famille.finances.metier.outils.GestionEuros.arrondirEuros;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
import java.util.TreeMap;

/**
 * @param id             id technique du compte
 * @param nom            nom du compte
 * @param balanceInitial balance initiale à l'ouverture du compte
 * @param type           type de compte
 * @param tauxInterets   la map triée par date des taux d'intérêts à appliquer si besoin
 */
public record Compte(long id, String nom, BigDecimal balanceInitial, LocalDate dateDebut,
                     TypeCompte type, TreeMap<LocalDate, TauxInteret> tauxInterets) {
    public BigDecimal tauxInteret(final LocalDate date) {
        final Map.Entry<LocalDate, TauxInteret> entree = tauxInterets.floorEntry(date);
        return entree == null ? arrondirEuros(BigDecimal.ZERO) : entree.getValue().taux();
    }
}
