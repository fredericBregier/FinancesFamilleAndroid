package org.famille.finances.configuration;

import android.content.Context;
import android.content.SharedPreferences;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class AndroidFinancesConfigStore {
    private static final String PREFS_NAME = "finances_config";
    private static final String KEY_CHEMIN_BDD = "stockage.chemin_bdd";
    private static final String KEY_CHEMIN_SAUVEGARDE = "stockage.chemin_sauvegarde";
    private static final String KEY_MAX_BACKUPS = "stockage.max_backups";
    private static final String KEY_NOM_COURANT = "base.nom_courant";
    private static final String KEY_HISTORIQUE = "base.historique_json";
    private static final String KEY_MAX_HISTORIQUE = "base.max_historique";
    private static final String KEY_ANNEES_FUTURES = "graphiques.annees_futures";
    private static final String KEY_EXCLURE_VIREMENTS = "graphiques.exclure_virements_defaut";
    private static final String KEY_PROJECTION_ANNEES = "graphiques.projection_annees";
    private static final String KEY_MIN_ANNEE_PROJ = "graphiques.min_annee_projection";
    private static final String KEY_MAX_ANNEE_PROJ = "graphiques.max_annee_projection";
    private static final String KEY_EDITION_COMPTES_NATURES = "edition.comptes_natures_actif";
    private final SharedPreferences prefs;
    private final ObjectMapper mapper;

    public AndroidFinancesConfigStore(final Context context, final ObjectMapper mapper) {
        final Context appContext = Objects.requireNonNull(context).getApplicationContext();
        this.prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        this.mapper = Objects.requireNonNull(mapper);
    }

    public FinancesConfig load() {
        final FinancesConfig d = FinancesConfig.defaults();

        final Optional<String> cheminBdd = readOptional(KEY_CHEMIN_BDD);
        final Optional<String> cheminSauvegarde = readOptional(KEY_CHEMIN_SAUVEGARDE);
        final int maxBackups = prefs.getInt(KEY_MAX_BACKUPS, d.stockage().maxBackups());

        final String nomCourant = prefs.getString(KEY_NOM_COURANT, d.base().nomCourant());
        final List<String> historique = readHistorique(d.base().historique());
        final int maxHistorique = prefs.getInt(KEY_MAX_HISTORIQUE, d.base().maxHistorique());

        final int anneesFutures = prefs.getInt(KEY_ANNEES_FUTURES, d.graphiques().anneesFutures());
        final boolean exclureVirements =
                prefs.getBoolean(KEY_EXCLURE_VIREMENTS, d.graphiques().exclureVirementsDefaut());
        final int projectionAnnees =
                prefs.getInt(KEY_PROJECTION_ANNEES, d.graphiques().projectionAnnees());
        final int minAnneeProj =
                prefs.getInt(KEY_MIN_ANNEE_PROJ, d.graphiques().minAnneeProjection());
        final int maxAnneeProj =
                prefs.getInt(KEY_MAX_ANNEE_PROJ, d.graphiques().maxAnneeProjection());

        final boolean editionComptesNaturesActif =
                prefs.getBoolean(KEY_EDITION_COMPTES_NATURES, d.edition().comptesNaturesActif());

        return new FinancesConfig(
                new FinancesConfig.StockageConfig(cheminBdd, cheminSauvegarde, maxBackups),
                new FinancesConfig.BaseConfig(nomCourant, historique, maxHistorique),
                new FinancesConfig.GraphiquesConfig(anneesFutures, exclureVirements,
                        projectionAnnees, minAnneeProj, maxAnneeProj),
                new FinancesConfig.EditionConfig(editionComptesNaturesActif));
    }

    public void save(final FinancesConfig config) {
        Objects.requireNonNull(config);
        final SharedPreferences.Editor editor = prefs.edit();

        putOptional(editor, KEY_CHEMIN_BDD, config.stockage().cheminBdd());
        putOptional(editor, KEY_CHEMIN_SAUVEGARDE, config.stockage().cheminSauvegarde());
        editor.putInt(KEY_MAX_BACKUPS, config.stockage().maxBackups());

        editor.putString(KEY_NOM_COURANT, config.base().nomCourant());
        editor.putString(KEY_HISTORIQUE, writeHistorique(config.base().historique()));
        editor.putInt(KEY_MAX_HISTORIQUE, config.base().maxHistorique());

        editor.putInt(KEY_ANNEES_FUTURES, config.graphiques().anneesFutures());
        editor.putBoolean(KEY_EXCLURE_VIREMENTS, config.graphiques().exclureVirementsDefaut());
        editor.putInt(KEY_PROJECTION_ANNEES, config.graphiques().projectionAnnees());
        editor.putInt(KEY_MIN_ANNEE_PROJ, config.graphiques().minAnneeProjection());
        editor.putInt(KEY_MAX_ANNEE_PROJ, config.graphiques().maxAnneeProjection());

        editor.putBoolean(KEY_EDITION_COMPTES_NATURES, config.edition().comptesNaturesActif());

        editor.apply();
    }

    private Optional<String> readOptional(final String key) {
        final String value = prefs.getString(key, null);
        return (value == null || value.isBlank()) ? Optional.empty() : Optional.of(value);
    }

    private void putOptional(final SharedPreferences.Editor editor, final String key,
                             final Optional<String> value) {
        if (value != null && value.isPresent() && !value.get().isBlank()) {
            editor.putString(key, value.get());
        } else {
            editor.remove(key);
        }
    }

    private List<String> readHistorique(final List<String> fallback) {
        final String raw = prefs.getString(KEY_HISTORIQUE, null);
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        try {
            return mapper.readValue(raw, new TypeReference<List<String>>() {
            });
        } catch (final Exception e) {
            return fallback;
        }
    }

    private String writeHistorique(final List<String> historique) {
        try {
            return mapper.writeValueAsString(historique == null ? List.of() : historique);
        } catch (final Exception e) {
            return "[]";
        }
    }
}