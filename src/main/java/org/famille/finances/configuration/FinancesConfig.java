package org.famille.finances.configuration;

import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;

import java.util.List;
import java.util.Optional;

import static org.famille.finances.configuration.ConfigurationFinancesService.BASE_NOM_FINANCES;
import static org.famille.finances.configuration.ConfigurationFinancesService.DEFAULT_FUTURE_PROJECTION;
import static org.famille.finances.configuration.ConfigurationFinancesService.DEFAUT_ANNEES_FUTURES;
import static org.famille.finances.configuration.ConfigurationFinancesService.MAXIMUM_ANNEE_PROJECTION;
import static org.famille.finances.configuration.ConfigurationFinancesService.MAX_SAUVEGARDES_AUTO;
import static org.famille.finances.configuration.ConfigurationFinancesService.MINIMUM_ANNEE_PROJECTION;

@ConfigMapping(prefix = "org/famille/finances")
public interface FinancesConfig {

    StockageConfig stockage();

    BaseConfig base();

    GraphiquesConfig graphiques();

    interface StockageConfig {
        // Optionnel : si vide, se déduit de cheminReference() -> <reference>/donnees
        @WithDefault("")
        Optional<String> cheminBdd();

        // Optionnel : si vide, se déduit de cheminReference() -> <reference>/sauvegardes
        @WithDefault("")
        Optional<String> cheminSauvegarde();

        @WithDefault("" + MAX_SAUVEGARDES_AUTO)
        int maxBackups();
    }

    interface BaseConfig {
        @WithDefault(BASE_NOM_FINANCES)
        String nomCourant();

        @WithDefault(BASE_NOM_FINANCES)
        List<String> historique();

        @WithDefault("" + MAX_SAUVEGARDES_AUTO)
        int maxHistorique();
    }

    interface GraphiquesConfig {
        @WithDefault("" + DEFAUT_ANNEES_FUTURES)
        int anneesFutures();

        @WithDefault("true")
        boolean exclureVirementsDefaut();

        @WithDefault("" + DEFAULT_FUTURE_PROJECTION)
        int projectionAnnees();

        @WithDefault("" + MINIMUM_ANNEE_PROJECTION)
        int minAnneeProjection();

        @WithDefault("" + MAXIMUM_ANNEE_PROJECTION)
        int maxAnneeProjection();
    }
}