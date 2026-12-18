package org.famille.finances.configuration;

import io.quarkus.logging.Log;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.famille.finances.configuration.ConfigurationFinancesService;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

@ApplicationScoped
public class SauvegardeConfigurationService {

    public static final String CLE_JDBC_URL = "quarkus.datasource.jdbc.url";
    public static final String CLE_BASE_NOM_COURANT = "finances.base.nom-courant";
    public static final String CLE_BASE_HISTORIQUE = "finances.base.historique";
    public static final String CLE_BASE_MAX_HISTORIQUE = "finances.base.max-historique";

    public static final String CLE_STOCKAGE_CHEMIN_BDD = "finances.stockage.chemin-bdd";
    public static final String CLE_STOCKAGE_CHEMIN_SAUVEGARDE =
            "finances.stockage.chemin-sauvegarde";
    public static final String CLE_STOCKAGE_MAX_BACKUPS = "finances.stockage.max-backups";

    public static final String CLE_GRAPHIQUES_ANNEES_FUTURES = "finances.graphiques.annees-futures";
    public static final String CLE_GRAPHIQUES_EXCLURE_VIREMENTS =
            "finances.graphiques.exclure-virements-defaut";
    public static final String CLE_GRAPHIQUES_PROJECTION_ANNEES =
            "finances.graphiques.projection-annees";
    public static final String CLE_GRAPHIQUES_MIN_ANNEE =
            "finances.graphiques.min-annee-projection";
    public static final String CLE_GRAPHIQUES_MAX_ANNEE =
            "finances.graphiques.max-annee-projection";

    private final ConfigurationFinancesService configurationService;

    public SauvegardeConfigurationService(final ConfigurationFinancesService configurationService) {
        this.configurationService = configurationService;
    }

    public void enregistrerSurchargesAutomatiquement() throws IOException {
        final Path fichierCible = getFichierConfigurationExterne();
        final Path dossierConfig = fichierCible.getParent();
        Files.createDirectories(dossierConfig);
        Files.createDirectories(configurationService.dossierBdd());
        Files.createDirectories(configurationService.dossierSauvegardes());

        final Map<String, String> cles = construireMapConfiguration();
        final String contenu = formaterProperties(cles);

        final Path fichierTemporaire =
                Files.createTempFile(dossierConfig, "application-", ".properties.tmp");
        Log.warnf("Temp %s Cible %s Contenu\n%s", fichierTemporaire, fichierCible, contenu);
        try {
            Files.writeString(fichierTemporaire, contenu, StandardCharsets.UTF_8);
            deplacerAtomiquement(fichierTemporaire, fichierCible);
        } finally {
            Files.deleteIfExists(fichierTemporaire);
        }
    }

    public Path getFichierConfigurationExterne() {
        return configurationService.fichierConfiguration();
    }

    private Map<String, String> construireMapConfiguration() {
        final Map<String, String> map = new LinkedHashMap<>();

        final String cheminBase =
                configurationService.cheminBaseCourante().toString().replace('\\', '/');
        map.put(CLE_JDBC_URL, "jdbc:h2:file:" + cheminBase);

        map.put(CLE_BASE_NOM_COURANT, configurationService.getNomBaseCourant());
        final String historiqueSerialise = configurationService.getHistoriqueBases().stream()
                .map(s -> s.replace(",", "").trim()).filter(s -> !s.isEmpty())
                .collect(Collectors.joining(","));
        map.put(CLE_BASE_HISTORIQUE, historiqueSerialise);
        map.put(CLE_BASE_MAX_HISTORIQUE, Integer.toString(configurationService.getMaxHistorique()));

        map.put(CLE_STOCKAGE_CHEMIN_BDD, configurationService.cheminBddSaisi().replace('\\', '/'));
        map.put(CLE_STOCKAGE_CHEMIN_SAUVEGARDE,
                configurationService.cheminSauvegardeSaisi().replace('\\', '/'));
        map.put(CLE_STOCKAGE_MAX_BACKUPS, Integer.toString(configurationService.getMaxBackups()));

        map.put(CLE_GRAPHIQUES_ANNEES_FUTURES,
                Integer.toString(configurationService.getAnneesFutures()));
        map.put(CLE_GRAPHIQUES_EXCLURE_VIREMENTS,
                Boolean.toString(configurationService.isExclureVirementsDefaut()));
        map.put(CLE_GRAPHIQUES_PROJECTION_ANNEES,
                Integer.toString(configurationService.getProjectionAnnees()));
        map.put(CLE_GRAPHIQUES_MIN_ANNEE,
                Integer.toString(configurationService.getMinAnneeProjection()));
        map.put(CLE_GRAPHIQUES_MAX_ANNEE,
                Integer.toString(configurationService.getMaxAnneeProjection()));

        return map;
    }

    private static String formaterProperties(final Map<String, String> entrees) {
        final StringBuilder sb = new StringBuilder();
        sb.append("# Configuration portable générée automatiquement\n");
        for (final Map.Entry<String, String> entry : entrees.entrySet()) {
            sb.append(echapperCle(entry.getKey())).append('=')
                    .append(echapperValeur(entry.getValue())).append('\n');
        }
        return sb.toString();
    }

    private static void deplacerAtomiquement(final Path source, final Path cible) throws
            IOException {
        try {
            Files.move(source, cible, StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE);
        } catch (final AtomicMoveNotSupportedException e) {
            Files.move(source, cible, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static String echapperCle(final String cle) {
        return cle.replace("\\", "\\\\").replace(" ", "\\ ").replace(":", "\\:")
                .replace("=", "\\=");
    }

    private static String echapperValeur(final String valeur) {
        if (valeur == null) {
            return "";
        }
        return valeur.replace("\\", "\\\\").replace("\n", "\\n").replace("\r", "\\r");
    }
}