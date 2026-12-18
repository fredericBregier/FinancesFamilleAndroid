package org.famille.finances.configuration;

import io.quarkus.logging.Log;
import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.ApplicationScoped;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

@ApplicationScoped
public class ConfigurationFinancesService {
    private static final Logger Log = LoggerFactory.getLogger(ConfigurationFinancesService.class);

    public static final String APPLICATION_PROPERTIES = "application.properties";
    public static final String FINANCES_FAMILLE_ROOT = ".finances-famille";
    public static final String SAUVEGARDE_FINANCES = "sauvegarde-finances";
    public static final String USER_HOME = "user.home";
    public static final String DONNEES_DOSSIER = "donnees";
    public static final String SAUVEGARDES_DOSSIER = "sauvegardes";
    public static final String BASE_NOM_FINANCES = "org/famille/finances";
    public static final long ID_SOLDE_OPERATION = 1;
    public static final long ID_PEREQUATION_OPERATION = 2;
    public static final long ID_INTERETS_OPERATION = 3;
    public static final long ID_VIREMENT_OPERATION = 4;
    public static final int MIN_SAUVEGARDES_AUTO = 1;
    public static final int MAX_SAUVEGARDES_AUTO = 50;
    public static final int MIN_HISTORIQUE = 1;
    public static final int MAX_HISTORIQUE = 30;
    public static final int MIN_ANNEES_FUTURES = 5;
    public static final int DEFAUT_ANNEES_FUTURES = 30;
    public static final String DEFAUT_CONFIG_DOSSIER = "config";
    public static final int MIN_PROJECTION_ANNEES = 5;
    public static final int DEFAULT_FUTURE_PROJECTION = 5;
    public static final int MINIMUM_ANNEE_PROJECTION = 2020;
    public static final int MAXIMUM_ANNEE_PROJECTION = 2100;
    public static final int ANNEE_2000 = 2000;
    public static final int MIN_ECART_PROJECTION = 100;

    private final FinancesConfig config;
    private final Path racineApplication;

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

    public ConfigurationFinancesService(final FinancesConfig config) {
        this.config = config;
        this.racineApplication = resoudreRacineApplication();
        this.cheminBdd = normaliserTexte(config.stockage().cheminBdd().orElse(""));
        this.cheminSauvegarde = normaliserTexte(config.stockage().cheminSauvegarde().orElse(""));

        this.nomBaseCourant = normaliserNomBase(config.base().nomCourant());
        this.maxBackups = Math.max(MIN_SAUVEGARDES_AUTO, config.stockage().maxBackups());
        this.maxHistoriqueBases = Math.max(MIN_HISTORIQUE, config.base().maxHistorique());
        this.historiqueCourant =
                initialiserHistorique(config.base().historique(), this.nomBaseCourant,
                        this.maxHistoriqueBases);

        this.anneesFutures = Math.max(MIN_ANNEES_FUTURES, config.graphiques().anneesFutures());
        this.exclureVirementsDefaut = config.graphiques().exclureVirementsDefaut();
        this.projectionAnnees =
                Math.max(MIN_PROJECTION_ANNEES, config.graphiques().projectionAnnees());
        this.minAnneeProjection = config.graphiques().minAnneeProjection();
        this.maxAnneeProjection = config.graphiques().maxAnneeProjection();

        Log.warn("Config finale: racine={} bdd={} sauv={} base={}", racineApplication,
                dossierBdd(), dossierSauvegardes(), nomBaseCourant);
    }

    private Path resoudreRacineApplication() {
        final Path courant = Path.of("").toAbsolutePath().normalize();
        final Path candidatExecutable = detecterDossierExecutable().orElse(null);
        final Path candidatLocalisation = detecterDossierCodeSource().orElse(courant);

        final Optional<Path> racineTrouvee =
                Stream.of(candidatExecutable, candidatLocalisation, courant)
                        .filter(Objects::nonNull).filter(this::estRepertoireUtilisable).findFirst();

        if (racineTrouvee.isPresent()) {
            return racineTrouvee.get();
        }

        final Path secoursHome =
                Path.of(System.getProperty(USER_HOME), FINANCES_FAMILLE_ROOT).toAbsolutePath()
                        .normalize();
        Log.warn("Racine non accessible en écriture ({}), repli sur {}", candidatLocalisation,
                secoursHome);
        return secoursHome;
    }

    // --- Saisies brutes (pour formulaires / persistance) ---

    private static String normaliserTexte(final String texte) {
        return texte == null ? "" : texte.trim();
    }

    private static String normaliserNomBase(final String nom) {
        if (nom == null || nom.isBlank()) {
            return BASE_NOM_FINANCES;
        }
        return nom.trim();
    }

    // --- Chemins effectifs résolus (toujours non nuls) ---

    private static List<String> initialiserHistorique(final List<String> source,
                                                      final String baseCourante, final int max) {
        final List<String> base = new ArrayList<>();
        base.add(baseCourante);
        if (source != null) {
            for (final String item : source) {
                final String propre = normaliserNomBase(item);
                if (!propre.isBlank()) {
                    base.add(propre);
                }
            }
        }
        return ajouterEnTete(base, baseCourante, max);
    }

    public Path dossierBdd() {
        if (!cheminBdd.isBlank()) {
            return resoudreDepuisRacine(cheminBdd);
        }
        return racineApplication.resolve(DONNEES_DOSSIER).normalize();
    }

    public Path dossierSauvegardes() {
        if (!cheminSauvegarde.isBlank()) {
            return resoudreDepuisRacine(cheminSauvegarde);
        }
        return racineApplication.resolve(SAUVEGARDES_DOSSIER).normalize();
    }

    private Optional<Path> detecterDossierExecutable() {
        try {
            final var cmdOpt = ProcessHandle.current().info().command();
            if (cmdOpt.isEmpty()) {
                return Optional.empty();
            }
            Path exe = Path.of(cmdOpt.get()).toAbsolutePath().normalize();
            final String nomExe =
                    exe.getFileName() != null ? exe.getFileName().toString().toLowerCase() : "";
            if (nomExe.startsWith("java")) {
                return Optional.empty();
            }
            if (Files.isRegularFile(exe)) {
                exe = exe.getParent();
            }
            return Optional.ofNullable(remonterHorsDossiersTechniques(exe));
        } catch (final Exception e) {
            return Optional.empty();
        }
    }

    private Optional<Path> detecterDossierCodeSource() {
        try {
            final var location =
                    ConfigurationFinancesService.class.getProtectionDomain().getCodeSource()
                            .getLocation();
            if (location == null) {
                return Optional.empty();
            }
            Path chemin = Path.of(location.toURI()).toAbsolutePath().normalize();
            if (Files.isRegularFile(chemin)) {
                chemin = chemin.getParent();
            }
            return Optional.ofNullable(remonterHorsDossiersTechniques(chemin));
        } catch (final Exception e) {
            return Optional.empty();
        }
    }

    private boolean estRepertoireUtilisable(final Path dossier) {
        if (dossier == null) {
            return false;
        }
        try {
            Files.createDirectories(dossier);
            final Path test = Files.createTempFile(dossier, ".write-test-", ".tmp");
            Files.deleteIfExists(test);
            return true;
        } catch (final IOException e) {
            return false;
        }
    }

    // --- Mutations contrôlées ---

    private static List<String> ajouterEnTete(final List<String> existants, final String premier,
                                              final int max) {
        final Set<String> ordonne = new LinkedHashSet<>();
        if (premier != null && !premier.isBlank()) {
            ordonne.add(premier.trim());
        }
        if (existants != null) {
            for (final String item : existants) {
                if (item != null && !item.isBlank()) {
                    ordonne.add(item.trim());
                }
            }
        }
        final List<String> resultat = new ArrayList<>(ordonne);
        if (resultat.size() > max) {
            return resultat.subList(0, max);
        }
        return resultat;
    }

    private Path resoudreDepuisRacine(final String chemin) {
        final Path p = Path.of(chemin.trim());
        if (p.isAbsolute()) {
            return p.normalize();
        }
        return racineApplication.resolve(p).normalize();
    }

    private static Path remonterHorsDossiersTechniques(final Path cheminInitial) {
        if (cheminInitial == null) {
            return null;
        }
        Path courant = cheminInitial.normalize();
        while (courant != null && courant.getFileName() != null) {
            final String nom = courant.getFileName().toString();
            if ("app".equalsIgnoreCase(nom) || "lib".equalsIgnoreCase(nom) ||
                    "quarkus".equalsIgnoreCase(nom) || "target".equalsIgnoreCase(nom)) {
                return courant.getParent() != null ? courant.getParent().normalize() : courant;
            }
            courant = courant.getParent();
        }
        return cheminInitial.normalize();
    }

    @PostConstruct
    void initialiserConfiguration() {
        this.maxHistoriqueBases = Math.max(MIN_HISTORIQUE, config.base().maxHistorique());
        this.nomBaseCourant = normaliserNomBase(config.base().nomCourant());

        final List<String> initiale = new ArrayList<>();
        for (final String entree : config.base().historique()) {
            if (entree == null) {
                continue;
            }
            final String propre = entree.trim();
            if (!propre.isEmpty() && !initiale.contains(propre)) {
                initiale.add(propre);
                if (initiale.size() >= this.maxHistoriqueBases) {
                    break;
                }
            }
        }

        if (!initiale.contains(this.nomBaseCourant)) {
            if (initiale.size() >= this.maxHistoriqueBases) {
                initiale.remove(this.maxHistoriqueBases);
            }
            initiale.add(0, this.nomBaseCourant);
        }

        this.historiqueCourant = initiale;
        assurerDossiersStockageExistants();
    }

    public void assurerDossiersStockageExistants() {
        creerDossierSiAbsent(dossierBdd());
        creerDossierSiAbsent(dossierSauvegardes());
    }

    private void creerDossierSiAbsent(final Path dossier) {
        if (dossier == null) {
            return;
        }
        try {
            Files.createDirectories(dossier);
        } catch (final IOException ex) {
            Log.warn("Impossible de créer le dossier {} : {}", dossier, ex.getMessage());
        }
    }

    // --- Accesseurs paramètres ---

    public String cheminBddSaisi() {
        return cheminBdd;
    }

    public String cheminSauvegardeSaisi() {
        return cheminSauvegarde;
    }

    public Path racineApplication() {
        return racineApplication;
    }

    public Path cheminBaseCourante() {
        return dossierBdd().resolve(nomBaseCourant).normalize();
    }

    public Path fichierConfiguration() {
        return racineApplication.resolve(DEFAUT_CONFIG_DOSSIER).resolve(APPLICATION_PROPERTIES)
                .normalize();
    }

    public void definirCheminBdd(final String cheminBdd) {
        this.cheminBdd = normaliserTexte(cheminBdd);
        creerDossierSiAbsent(dossierBdd());
    }

    public void definirCheminSauvegarde(final String cheminSauvegarde) {
        this.cheminSauvegarde = normaliserTexte(cheminSauvegarde);
        creerDossierSiAbsent(dossierSauvegardes());
    }

    public void basculerVersBase(final String nouveauNomBase) {
        final String propre = normaliserNomBase(nouveauNomBase);
        this.nomBaseCourant = propre;
        enregistrerDansHistorique(propre);
    }

    private void enregistrerDansHistorique(final String nomBase) {
        final String propre = nomBase == null ? "" : nomBase.trim();
        if (propre.isEmpty()) {
            return;
        }
        final List<String> miseAJour = new ArrayList<>();
        miseAJour.add(propre);
        for (final String existante : getHistoriqueBases()) {
            if (!existante.isBlank() && !existante.equals(propre)) {
                miseAJour.add(existante);
                if (miseAJour.size() >= getMaxHistorique()) {
                    break;
                }
            }
        }
        definirHistoriqueBases(miseAJour);
    }

    // --- Helpers internes ---

    public List<String> getHistoriqueBases() {
        return List.copyOf(historiqueCourant);
    }

    public int getMaxHistorique() {
        return Math.max(MIN_HISTORIQUE, maxHistoriqueBases);
    }

    private void definirHistoriqueBases(final List<String> nouvelHistorique) {
        final List<String> nettoye = new ArrayList<>();
        if (nouvelHistorique != null) {
            for (final String element : nouvelHistorique) {
                if (element == null) {
                    continue;
                }
                final String propre = element.trim();
                if (!propre.isEmpty() && !nettoye.contains(propre)) {
                    nettoye.add(propre);
                    if (nettoye.size() >= getMaxHistorique()) {
                        break;
                    }
                }
            }
        }
        this.historiqueCourant = nettoye;
    }

    public void definirMaxBackups(final int maxBackups) {
        if (maxBackups < 1) {
            throw new IllegalArgumentException("maxBackups doit être supérieur ou égal à 1.");
        }
        this.maxBackups = maxBackups;
    }

    public void definirMaxHistoriqueBases(final int maxHistoriqueBases) {
        if (maxHistoriqueBases < 1) {
            throw new IllegalArgumentException(
                    "maxHistoriqueBases doit être supérieur ou égal à 1.");
        }
        this.maxHistoriqueBases = maxHistoriqueBases;
        if (this.historiqueCourant.size() > this.maxHistoriqueBases) {
            this.historiqueCourant =
                    new ArrayList<>(this.historiqueCourant.subList(0, this.maxHistoriqueBases));
        }
    }

    public void definirParametresGraphiques(final int anneesFutures,
                                            final boolean exclureVirementsDefaut,
                                            final int projectionAnnees,
                                            final int minAnneeProjection,
                                            final int maxAnneeProjection) {
        if (minAnneeProjection > maxAnneeProjection) {
            throw new IllegalArgumentException(
                    "minAnneeProjection ne peut pas dépasser maxAnneeProjection.");
        }
        this.anneesFutures = Math.max(MIN_ANNEES_FUTURES, anneesFutures);
        this.exclureVirementsDefaut = exclureVirementsDefaut;
        this.projectionAnnees = Math.max(MIN_PROJECTION_ANNEES, projectionAnnees);
        this.minAnneeProjection = minAnneeProjection;
        this.maxAnneeProjection = maxAnneeProjection;
    }

    public String getNomBaseCourant() {
        return nomBaseCourant;
    }

    public int getMaxBackups() {
        return Math.max(MIN_SAUVEGARDES_AUTO, maxBackups);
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

    public int getMaxAnneeProjection() {
        return Math.max(getMinAnneeProjection() + MIN_ECART_PROJECTION, maxAnneeProjection);
    }

    public int getMinAnneeProjection() {
        return Math.max(ANNEE_2000, minAnneeProjection);
    }
}