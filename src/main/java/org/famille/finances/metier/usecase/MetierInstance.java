package org.famille.finances.metier.usecase;

import org.famille.finances.metier.proxy.JfxMetierInterface;

public class MetierInstance {
    private static final MetierInstance instance = new MetierInstance();

    private final JfxMetierInterface jfxMetierInterface;
    private final CalculDeltaAjustement calculDeltaAjustement;
    private final CalculParMois calculParMois;
    private final Interet interet;
    private final ServiceProjection serviceProjection;
    private final StatistiquesDepensesNatureService statistiquesDepensesNatureService;
    private final VirementService virementService;

    MetierInstance() {
        this.jfxMetierInterface = new JfxMetierInterface();
        this.interet = new Interet();
        this.calculParMois = new CalculParMois(interet, jfxMetierInterface);
        this.statistiquesDepensesNatureService =
                new StatistiquesDepensesNatureService(calculParMois, jfxMetierInterface);
        this.calculDeltaAjustement = new CalculDeltaAjustement(interet, statistiquesDepensesNatureService, jfxMetierInterface);
        this.serviceProjection = new ServiceProjection(calculParMois, jfxMetierInterface);
        this.virementService = new VirementService(calculDeltaAjustement, jfxMetierInterface);
    }

    public static CalculDeltaAjustement getInstanceCalculDeltaAjustement() {
        return instance.calculDeltaAjustement;
    }

    public static CalculParMois getInstanceCalculParMois() {
        return instance.calculParMois;
    }

    public static Interet getInstanceInteret() {
        return instance.interet;
    }

    public static ServiceProjection getInstanceServiceProjection() {
        return instance.serviceProjection;
    }

    public static StatistiquesDepensesNatureService getInstanceStatistiquesDepensesNatureService() {
        return instance.statistiquesDepensesNatureService;
    }

    public static VirementService getInstanceVirementService() {
        return instance.virementService;
    }
}
