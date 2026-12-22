package org.famille.finances.metier.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * @param id              id technique de l'opération
 * @param idCompte        id technique du compte associé à cette opération
 * @param idNature        id technique de la idNature de l'opération (thème=
 * @param label           label de l'opération
 * @param montant         montant de l'opération
 * @param typeTransaction type de la transaction associée à l'opération
 * @param typeFrequence   type de fréquence de l'opération
 * @param frequence       en cas de répétition, intervalle selon le type de fréquence (défaut à 1)
 * @param debut           date de début de l'opération (ou date simple pour la Transaction UNIQUE)
 * @param fin             date de fin de l'opération répétée (ou null si fin non déterminée)
 */
public record Operation(long id, long idCompte, long idNature, String label, BigDecimal montant,
                        TypeTransaction typeTransaction, TypeFrequence typeFrequence, int frequence,
                        LocalDate debut, LocalDate fin, UUID virement) {
    public boolean activeACetteDate(final LocalDate date) {
        if (date.isBefore(debut) || (fin != null && date.isAfter(fin))) {
            return false;
        }
        switch (typeFrequence) {
            case UNIQUE -> {
                return date.equals(debut);
            }
            case HEBDOMADAIRE -> {
                final long joursEntre = ChronoUnit.DAYS.between(debut, date);
                if (joursEntre < 0 || joursEntre % 7 != 0) {
                    return false;
                }
                final long semainesEntre = joursEntre / 7;
                return frequence == 0 || semainesEntre % frequence == 0;
            }
            case MENSUEL -> {
                final int jourCible = Math.min(debut.getDayOfMonth(), date.lengthOfMonth());
                if (date.getDayOfMonth() != jourCible) {
                    return false;
                }
                final long moisEntre =
                        ChronoUnit.MONTHS.between(debut.withDayOfMonth(1), date.withDayOfMonth(1));
                return moisEntre >= 0 && (frequence == 0 || moisEntre % frequence == 0);
            }
            case ANNUEL -> {
                if (!date.getMonth().equals(debut.getMonth()) ||
                        date.getDayOfMonth() != debut.getDayOfMonth()) {
                    return false;
                }
                final long anneesEntre =
                        ChronoUnit.YEARS.between(debut.withDayOfMonth(1), date.withDayOfMonth(1));
                return anneesEntre >= 0 && (frequence == 0 || anneesEntre % frequence == 0);
            }
            default -> {
                return false;
            }
        }
    }

    public List<LocalDate> occurrencesDansIntervalle(final LocalDate start, final LocalDate end) {
        if (start == null || end == null || end.isBefore(start)) {
            return List.of();
        }
        final LocalDate borneDebut = debut.isAfter(start) ? debut : start;
        final LocalDate borneFin = (fin != null && fin.isBefore(end)) ? fin : end;
        if (borneFin.isBefore(borneDebut)) {
            return List.of();
        }

        return switch (typeFrequence) {
            case UNIQUE ->
                    (!debut.isBefore(borneDebut) && !debut.isAfter(borneFin)) ? List.of(debut) :
                            List.of();
            case HEBDOMADAIRE, MENSUEL, ANNUEL -> {
                final List<LocalDate> occurrences = new ArrayList<>();
                for (LocalDate d = borneDebut; !d.isAfter(borneFin); d = d.plusDays(1)) {
                    if (activeACetteDate(d)) {
                        occurrences.add(d);
                    }
                }
                yield occurrences;
            }
        };
    }

    public boolean estActiveDansIntervalle(final LocalDate start, final LocalDate end) {
        return !occurrencesDansIntervalle(start, end).isEmpty();
    }

    public List<OperationAffichage> transformerPourIntervalle(final LocalDate start,
                                                              final LocalDate end) {
        return occurrencesDansIntervalle(start, end).stream().map(this::transforme).toList();
    }

    public OperationAffichage transforme(final LocalDate date) {
        return new OperationAffichage(id, idCompte, idNature, label, montant, typeTransaction,
                typeFrequence, date, frequence, debut, fin, virement);
    }
}
