package org.famille.finances.metier.usecase;

import org.famille.finances.metier.outils.GestionEuros;

import java.math.BigDecimal;
import java.math.MathContext;
import java.time.LocalDate;
import java.util.Map;
import java.util.Objects;

/**
 * Calculs financiers pour la simulation et le suivi dynamique d'un prêt bancaire
 * (hors assurance emprunteur, sauf si intégrée dans le taux annuel).
 */
public final class CalculPretBancaire {

    private static final int MAX_MOIS = 600;
    private static final BigDecimal CENT = BigDecimal.valueOf(100);
    private static final BigDecimal DOUZE = BigDecimal.valueOf(12);

    private CalculPretBancaire() {
    }

    public static ResultatSimulationPret calculerMensualite(final BigDecimal capital,
                                                            final BigDecimal tauxAnnuelPct,
                                                            final int dureeMois,
                                                            final int decalageMois,
                                                            final LocalDate datePret) {
        final LocalDate dPret = datePret != null ? datePret : LocalDate.now();
        final int diff = Math.max(0, decalageMois);
        if (capital == null || capital.compareTo(BigDecimal.ZERO) <= 0 || dureeMois <= 0) {
            return erreur(dPret, diff, "Le capital et la durée doivent être strictement positifs.");
        }
        final BigDecimal taux =
                tauxAnnuelPct == null ? BigDecimal.ZERO : tauxAnnuelPct.max(BigDecimal.ZERO);
        final double r = tauxMensuel(taux);
        final double cap = capital.doubleValue();
        final double capEff = cap * Math.pow(1.0 + r, diff);
        final double mens = r == 0.0 ? capEff / dureeMois :
                capEff * (r / (1.0 - Math.pow(1.0 + r, -dureeMois)));

        final BigDecimal capArr = GestionEuros.arrondirEuros(capital);
        final BigDecimal capEffArr = GestionEuros.arrondirEuros(BigDecimal.valueOf(capEff));
        final BigDecimal mensArr = GestionEuros.arrondirEuros(BigDecimal.valueOf(mens));
        final BigDecimal interetsDiff = GestionEuros.arrondirEuros(capEffArr.subtract(capArr));

        final EtatPretVivant echeancier =
                simulerRestant(capEffArr, taux, mensArr, dPret.plusMonths(diff + 1L));
        final BigDecimal totalInt =
                GestionEuros.arrondirEuros(interetsDiff.add(echeancier.interetsRestantsEstimes()));
        final BigDecimal totalRemb = GestionEuros.arrondirEuros(capArr.add(totalInt));

        return new ResultatSimulationPret(capArr, capEffArr, taux, dureeMois, diff, mensArr,
                interetsDiff, totalInt, totalRemb, dPret, dPret.plusMonths(diff + 1L),
                dPret.plusMonths(diff + dureeMois), true, null);
    }

    public static ResultatSimulationPret calculerCapital(final BigDecimal mensualite,
                                                         final BigDecimal tauxAnnuelPct,
                                                         final int dureeMois,
                                                         final int decalageMois,
                                                         final LocalDate datePret) {
        final LocalDate dPret = datePret != null ? datePret : LocalDate.now();
        final int diff = Math.max(0, decalageMois);
        if (mensualite == null || mensualite.compareTo(BigDecimal.ZERO) <= 0 || dureeMois <= 0) {
            return erreur(dPret, diff,
                    "La mensualité et la durée doivent être strictement positives.");
        }
        final BigDecimal taux =
                tauxAnnuelPct == null ? BigDecimal.ZERO : tauxAnnuelPct.max(BigDecimal.ZERO);
        final double r = tauxMensuel(taux);
        final double m = mensualite.doubleValue();
        final double capEff =
                r == 0.0 ? m * dureeMois : m * ((1.0 - Math.pow(1.0 + r, -dureeMois)) / r);
        final double cap = capEff / Math.pow(1.0 + r, diff);

        final BigDecimal capArr = GestionEuros.arrondirEuros(BigDecimal.valueOf(cap));
        return calculerMensualite(capArr, taux, dureeMois, diff, dPret);
    }

    public static ResultatSimulationPret calculerDuree(final BigDecimal capital,
                                                       final BigDecimal mensualite,
                                                       final BigDecimal tauxAnnuelPct,
                                                       final int decalageMois,
                                                       final LocalDate datePret) {
        final LocalDate dPret = datePret != null ? datePret : LocalDate.now();
        final int diff = Math.max(0, decalageMois);
        if (capital == null || capital.compareTo(BigDecimal.ZERO) <= 0 || mensualite == null ||
                mensualite.compareTo(BigDecimal.ZERO) <= 0) {
            return erreur(dPret, diff,
                    "Le capital et la mensualité doivent être strictement positifs.");
        }
        final BigDecimal taux =
                tauxAnnuelPct == null ? BigDecimal.ZERO : tauxAnnuelPct.max(BigDecimal.ZERO);
        final double r = tauxMensuel(taux);
        final double capEff = capital.doubleValue() * Math.pow(1.0 + r, diff);
        final double m = mensualite.doubleValue();

        final int n;
        if (r == 0.0) {
            n = (int) Math.ceil(capEff / m);
        } else {
            final double interetMensuelInitial = capEff * r;
            if (m <= interetMensuelInitial) {
                return erreur(dPret, diff,
                        "Mensualité insuffisante pour couvrir les intérêts mensuels.");
            }
            n = (int) Math.ceil(-Math.log(1.0 - (interetMensuelInitial / m)) / Math.log(1.0 + r));
        }
        if (n <= 0 || n > MAX_MOIS) {
            return erreur(dPret, diff, "Durée calculée hors limite (> " + MAX_MOIS + " mois).");
        }
        return calculerMensualite(capital, taux, n, diff, dPret);
    }

    /**
     * Simule dynamiquement l'échéancier restant à partir d'un capital restant dû et d'une
     * mensualité courante.
     * Utilisé à la fois pour le détail d'un compte EMPRUNT et lors d'un ajustement de mensualité.
     */
    public static EtatPretVivant simulerRestant(final BigDecimal capitalRestantDu,
                                                final BigDecimal tauxAnnuelPct,
                                                final BigDecimal mensualiteActuelle,
                                                final LocalDate dateProchaineEcheance) {
        final BigDecimal capRest = GestionEuros.arrondirEuros(
                capitalRestantDu == null ? BigDecimal.ZERO : capitalRestantDu.max(BigDecimal.ZERO));
        final BigDecimal taux =
                tauxAnnuelPct == null ? BigDecimal.ZERO : tauxAnnuelPct.max(BigDecimal.ZERO);
        final BigDecimal mens = GestionEuros.arrondirEuros(
                mensualiteActuelle == null ? BigDecimal.ZERO :
                        mensualiteActuelle.max(BigDecimal.ZERO));
        final LocalDate dBase =
                dateProchaineEcheance != null ? dateProchaineEcheance : LocalDate.now();

        if (capRest.compareTo(BigDecimal.ZERO) <= 0) {
            return new EtatPretVivant(BigDecimal.ZERO, taux, mens, BigDecimal.ZERO, BigDecimal.ZERO,
                    0, dBase, BigDecimal.ZERO, true);
        }
        if (mens.compareTo(BigDecimal.ZERO) <= 0) {
            return new EtatPretVivant(capRest, taux, mens, BigDecimal.ZERO, capRest, 0, dBase,
                    capRest, false);
        }

        final double r = tauxMensuel(taux);
        double solde = capRest.doubleValue();
        double cumulInterets = 0.0;
        int mois = 0;

        while (solde > 0.005 && mois < MAX_MOIS) {
            final double interetMois = solde * r;
            if (mens.doubleValue() <= interetMois && r > 0.0) {
                return new EtatPretVivant(capRest, taux, mens, BigDecimal.ZERO, capRest, 0, dBase,
                        capRest, false);
            }
            double amort = mens.doubleValue() - interetMois;
            if (amort > solde) {
                amort = solde;
            }
            cumulInterets += interetMois;
            solde -= amort;
            mois++;
        }

        final BigDecimal intRest = GestionEuros.arrondirEuros(BigDecimal.valueOf(cumulInterets));
        final BigDecimal totalRest = GestionEuros.arrondirEuros(capRest.add(intRest));
        return new EtatPretVivant(capRest, taux, mens, intRest, totalRest, mois,
                dBase.plusMonths(Math.max(0, mois - 1L)), capRest, true);
    }

    private static double tauxMensuel(final BigDecimal tauxAnnuelPct) {
        return tauxAnnuelPct.divide(CENT, MathContext.DECIMAL128)
                .divide(DOUZE, MathContext.DECIMAL128).doubleValue();
    }

    private static ResultatSimulationPret erreur(final LocalDate dPret, final int diff,
                                                 final String message) {
        return new ResultatSimulationPret(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, 0,
                diff, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, dPret,
                dPret.plusMonths(diff + 1L), dPret, false, message);
    }

    private static BigDecimal tauxEffectif(final java.util.NavigableMap<LocalDate, BigDecimal> map,
                                           final LocalDate date) {
        if (map == null || map.isEmpty()) {
            return BigDecimal.ZERO;
        }
        final Map.Entry<LocalDate, BigDecimal> entry = map.floorEntry(date);
        final BigDecimal val = entry != null ? entry.getValue() :
                Objects.requireNonNull(map.firstEntry()).getValue();
        return val == null ? BigDecimal.ZERO : val.max(BigDecimal.ZERO);
    }

    public enum ModeCalculPret {
        MENSUALITE("Mensualité"), CAPITAL("Capital"), DUREE("Durée");

        private final String libelle;

        ModeCalculPret(final String libelle) {
            this.libelle = libelle;
        }

        public String libelle() {
            return libelle;
        }
    }

    public record ResultatSimulationPret(BigDecimal capitalEmprunte, BigDecimal capitalApresDiffere,
                                         BigDecimal tauxAnnuelPct, int dureeMois, int decalageMois,
                                         BigDecimal mensualite, BigDecimal interetsDiffere,
                                         BigDecimal totalInterets, BigDecimal totalRembourse,
                                         LocalDate datePret, LocalDate datePremierRemboursement,
                                         LocalDate dateFinEstimee, boolean valide,
                                         String messageErreur) {
    }

    public record EtatPretVivant(BigDecimal capitalRestantDu, BigDecimal tauxAnnuelPct,
                                 BigDecimal mensualiteActuelle, BigDecimal interetsRestantsEstimes,
                                 BigDecimal resteARembourserTotal, int nombreVersementsRestants,
                                 LocalDate dateFinEstimee, BigDecimal remboursementAnticipeComplet,
                                 boolean mensualiteSuffisante) {
    }
}
