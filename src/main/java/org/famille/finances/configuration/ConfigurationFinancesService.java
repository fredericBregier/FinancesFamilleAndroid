package org.famille.finances.configuration;

import android.content.Context;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class ConfigurationFinancesService {
    public static final String BASE_NOM_FINANCES = "org/famille/finances";
    public static final long ID_SOLDE_OPERATION = 1;
    public static final long ID_PEREQUATION_OPERATION = 2;
    public static final long ID_INTERETS_OPERATION = 3;
    public static final long ID_VIREMENT_OPERATION = 4;
    public static final int MIN_SAUVEGARDES_AUTO = 1;
    public static final int MAX_SAUVEGARDES_AUTO = 50;
    public static final int DEFAUT_SAUVEGARDES_AUTO = 10;
    public static final int MIN_HISTORIQUE = 1;
    public static final int MAX_HISTORIQUE = 30;
    public static final int MIN_ANNEES_FUTURES = 5;
    public static final int DEFAUT_ANNEES_FUTURES = 30;
    public static final int MIN_PROJECTION_ANNEES = 5;
    public static final int DEFAULT_FUTURE_PROJECTION = 5;
    public static final int MINIMUM_ANNEE_PROJECTION = 2020;
    public static final int MAXIMUM_ANNEE_PROJECTION = 2100;
    public static final int ANNEE_2000 = 2000;
    public static final int MIN_ECART_PROJECTION = 100;
    private static final Logger log = LoggerFactory.getLogger(ConfigurationFinancesService.class);
    private final Context appContext;
    private final AndroidFinancesConfigStore store;

    private String cheminBdd;
    private String cheminSauvegarde;
    private String nomBaseCourant;
    private List<String> historiqueCourant;
    private int maxBackups;
    private int maxHistoriqueBases;
    private int anneesFutures;
    private boolean exclureVirementsDefaut;
    private int projectionAnnees;
    private int minAnneeProjection;
    private int maxAnneeProjection;
    private boolean editionComptesNaturesActif;

    public ConfigurationFinancesService(final Context context,
                                        final AndroidFinancesConfigStore store) {
        this.appContext = Objects.requireNonNull(context).getApplicationContext();
        this.store = Objects.requireNonNull(store);
        chargerDepuisStore();
    }

    private static String normaliserTexte(final String texte) {
        return texte == null ? "" : texte.trim();
    }

    private static String normaliserNomBase(final String nom) {
        return (nom == null || nom.isBlank()) ? BASE_NOM_FINANCES : nom.trim();
    }

    private static List<String> initialiserHistorique(final List<String> source,
                                                      final String baseCourante, final int max) {
        final List<String> res = new ArrayList<>();
        res.add(baseCourante);
        if (source != null) {
            for (final String item : source) {
                final String propre = normaliserNomBase(item);
                if (!propre.isBlank() && !res.contains(propre)) {
                    res.add(propre);
                    if (res.size() >= max) {
                        break;
                    }
                }
            }
        }
        return res;
    }

    private void enregistrerDansStore() {
        final FinancesConfig config = new FinancesConfig(
                new FinancesConfig.StockageConfig(
                        cheminBdd.isBlank() ? java.util.Optional.empty() :
                                java.util.Optional.of(cheminBdd),
                        cheminSauvegarde.isBlank() ? java.util.Optional.empty() :
                                java.util.Optional.of(cheminSauvegarde),
                        getMaxBackups()
                ),
                new FinancesConfig.BaseConfig(
                        nomBaseCourant,
                        historiqueCourant,
                        maxHistoriqueBases
                ),
                new FinancesConfig.GraphiquesConfig(
                        anneesFutures,
                        exclureVirementsDefaut,
                        projectionAnnees,
                        minAnneeProjection,
                        maxAnneeProjection
                ),
                new FinancesConfig.EditionConfig(
                        editionComptesNaturesActif
                )
        );
        store.save(config);
    }

    public void chargerDepuisStore() {
        final FinancesConfig config = store.load();
        this.cheminBdd = normaliserTexte(config.stockage().cheminBdd().orElse(""));
        this.cheminSauvegarde = normaliserTexte(config.stockage().cheminSauvegarde().orElse(""));
        this.maxBackups = Math.max(MIN_SAUVEGARDES_AUTO, config.stockage().maxBackups());
        this.maxHistoriqueBases = Math.max(MIN_HISTORIQUE, config.base().maxHistorique());
        this.nomBaseCourant = normaliserNomBase(config.base().nomCourant());
        this.historiqueCourant =
                initialiserHistorique(config.base().historique(), this.nomBaseCourant,
                        this.maxHistoriqueBases);

        this.anneesFutures = Math.max(MIN_ANNEES_FUTURES, config.graphiques().anneesFutures());
        this.exclureVirementsDefaut = config.graphiques().exclureVirementsDefaut();
        this.projectionAnnees =
                Math.max(MIN_PROJECTION_ANNEES, config.graphiques().projectionAnnees());
        this.minAnneeProjection = config.graphiques().minAnneeProjection();
        this.maxAnneeProjection = config.graphiques().maxAnneeProjection();

        this.editionComptesNaturesActif =
                config.edition() == null || config.edition().comptesNaturesActif();

        assurerDossiersStockageExistants();
        log.info("Config Android chargée: base={} bdd={} sauv={}", nomBaseCourant, dossierBdd(),
                dossierSauvegardes());
    }

    public File dossierBdd() {
        if (!cheminBdd.isBlank()) {
            return new File(cheminBdd);
        }
        return new File(appContext.getFilesDir(), "donnees");
    }

    public File dossierSauvegardes() {
        if (!cheminSauvegarde.isBlank()) {
            return new File(cheminSauvegarde);
        }
        return new File(appContext.getFilesDir(), "sauvegardes");
    }

    public void assurerDossiersStockageExistants() {
        creerSiAbsent(dossierBdd());
        creerSiAbsent(dossierSauvegardes());
    }

    private void creerSiAbsent(final File dir) {
        if (dir != null && !dir.exists() && !dir.mkdirs()) {
            log.warn("Impossible de créer le dossier {}", dir.getAbsolutePath());
        }
    }

    public void basculerVersBase(final String nouveauNomBase) {
        this.nomBaseCourant = normaliserNomBase(nouveauNomBase);
        final List<String> maj = new ArrayList<>();
        maj.add(this.nomBaseCourant);
        for (final String existante : historiqueCourant) {
            if (!existante.equals(this.nomBaseCourant) && maj.size() < maxHistoriqueBases) {
                maj.add(existante);
            }
        }
        this.historiqueCourant = maj;
    }

    public String getNomBaseCourant() {
        return nomBaseCourant;
    }

    public List<String> getHistoriqueBases() {
        return List.copyOf(historiqueCourant);
    }

    public int getMaxBackups() {
        return Math.max(MIN_SAUVEGARDES_AUTO, maxBackups);
    }

    public void setMaxBackups(final int valeur) {
        this.maxBackups = Math.max(MIN_SAUVEGARDES_AUTO, Math.min(MAX_SAUVEGARDES_AUTO, valeur));
        enregistrerDansStore();
    }

    public int getAnneesFutures() {
        return Math.max(MIN_ANNEES_FUTURES, anneesFutures);
    }

    public boolean isExclureVirementsDefaut() {
        return exclureVirementsDefaut;
    }

    public int getProjectionAnnees() {
        return Math.max(MIN_PROJECTION_ANNEES, projectionAnnees);
    }

    public int getMinAnneeProjection() {
        return Math.max(ANNEE_2000, minAnneeProjection);
    }

    public int getMaxAnneeProjection() {
        return Math.max(getMinAnneeProjection() + MIN_ECART_PROJECTION, maxAnneeProjection);
    }

    public String nomFichierSqliteCourant() {
        final String brut = getNomBaseCourant();
        final String nettoye =
                brut.replace('/', '_').replace('\\', '_').replaceAll("[^a-zA-Z0-9._-]", "_");
        final String base = nettoye.isBlank() ? "finances" : nettoye;
        return base.endsWith(".db") ? base : base + ".db";
    }

    public boolean isEditionComptesNaturesActif() {
        return editionComptesNaturesActif;
    }

    public void setEditionComptesNaturesActif(final boolean actif) {
        this.editionComptesNaturesActif = actif;
        enregistrerDansStore();
    }
}