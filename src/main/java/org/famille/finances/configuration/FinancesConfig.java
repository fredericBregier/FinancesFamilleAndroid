package org.famille.finances.configuration;

import static org.famille.finances.configuration.ConfigurationFinancesService.BASE_NOM_FINANCES;
import static org.famille.finances.configuration.ConfigurationFinancesService.DEFAULT_FUTURE_PROJECTION;
import static org.famille.finances.configuration.ConfigurationFinancesService.DEFAUT_ANNEES_FUTURES;
import static org.famille.finances.configuration.ConfigurationFinancesService.DEFAUT_SAUVEGARDES_AUTO;
import static org.famille.finances.configuration.ConfigurationFinancesService.MAXIMUM_ANNEE_PROJECTION;
import static org.famille.finances.configuration.ConfigurationFinancesService.MAX_SAUVEGARDES_AUTO;
import static org.famille.finances.configuration.ConfigurationFinancesService.MINIMUM_ANNEE_PROJECTION;

import java.util.List;
import java.util.Optional;

public record FinancesConfig(StockageConfig stockage, BaseConfig base,
                             GraphiquesConfig graphiques, EditionConfig edition) {
    public static FinancesConfig defaults() {
        return new FinancesConfig(StockageConfig.defaults(), BaseConfig.defaults(),
                GraphiquesConfig.defaults(), EditionConfig.defaults());
    }

    public record EditionConfig(boolean comptesNaturesActif) {
        public static EditionConfig defaults() {
            return new EditionConfig(false);
        }
    }

    public record StockageConfig(Optional<String> cheminBdd, Optional<String> cheminSauvegarde,
                                 int maxBackups) {
        public static StockageConfig defaults() {
            return new StockageConfig(Optional.empty(), Optional.empty(), DEFAUT_SAUVEGARDES_AUTO);
        }
    }

    public record BaseConfig(String nomCourant, List<String> historique, int maxHistorique) {
        public static BaseConfig defaults() {
            return new BaseConfig(BASE_NOM_FINANCES, List.of(BASE_NOM_FINANCES),
                    DEFAUT_SAUVEGARDES_AUTO);
        }
    }

    public record GraphiquesConfig(int anneesFutures, boolean exclureVirementsDefaut,
                                   int projectionAnnees, int minAnneeProjection,
                                   int maxAnneeProjection) {
        public static GraphiquesConfig defaults() {
            return new GraphiquesConfig(DEFAUT_ANNEES_FUTURES, true, DEFAULT_FUTURE_PROJECTION,
                    MINIMUM_ANNEE_PROJECTION, MAXIMUM_ANNEE_PROJECTION);
        }
    }
}