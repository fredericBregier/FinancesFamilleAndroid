package org.famille.finances.application.projection;

public enum PaletteCompte {
    BLEU_OUTREMER("#1d6fa5"),
    ORANGE_BRULE("#d95f02"),
    VERT_EMERAUDE("#1b9e77"),
    VIOLET_IRIS("#7570b3"),
    MAGENTA_FRAMBOISE("#e7298a"),
    VERT_OLIVE("#66a61e"),
    OCRE_DORE("#e6ab02"),
    BRUN_CHATAIGNE("#a6761d"),
    BLEU_CIEL("#0099c6"),
    ROUGE_CARMIN("#dd4477"),
    VERT_SAPIN("#109618"),
    INDIGO_FONCE("#3b3eac"),
    CORAIL_VIF("#e6550d"),
    TURQUOISE("#17becf"),
    PRUNE("#8c564b"),
    CHARTREUSE("#bcbd22"),
    BLEU_ARDOISET("#3182bd"),
    ROUGE_CORAIL("#d62728"),
    VERT_MENTHE("#2ca02c"),
    VIOLET_MAUVE("#9467bd");

    private final String hex;

    PaletteCompte(final String hex) {
        this.hex = hex;
    }

    public static String couleurHexPourCompte(final Long compteId) {
        return pourCompte(compteId).hex();
    }

    public String hex() {
        return hex;
    }

    public static PaletteCompte pourCompte(final Long compteId) {
        if (compteId == null) {
            return BLEU_OUTREMER;
        }
        final PaletteCompte[] valeurs = values();
        final int index = Math.floorMod(Long.hashCode(compteId), valeurs.length);
        return valeurs[index];
    }
}