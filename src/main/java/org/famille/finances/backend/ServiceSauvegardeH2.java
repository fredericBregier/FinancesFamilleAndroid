package org.famille.finances.backend;

import io.agroal.api.AgroalDataSource;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.context.control.ActivateRequestContext;
import jakarta.persistence.Cache;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import org.famille.finances.configuration.ConfigurationFinancesService;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

@ApplicationScoped
public class ServiceSauvegardeH2 {

    public static final String EXTENSION_BASE_SQL = ".sql";
    public static final String EXTENSION_SQL = "*" + EXTENSION_BASE_SQL;
    public static final String FICHIER_SQL_DEFAUT =
            ConfigurationFinancesService.SAUVEGARDE_FINANCES + EXTENSION_BASE_SQL;
    public static final String MESSAGE_FICHIER_SQL = "Fichiers SQL (*.sql)";
    public static final String ARCHIVES_ZIP_ZIP = "Archives ZIP (*.zip)";
    public static final String EXTENSION_BASE_ZIP = ".zip";
    public static final String EXTENSION_ZIP = "*" + EXTENSION_BASE_ZIP;
    public static final String SAUVEGARDE_FINANCES_ZIP =
            ConfigurationFinancesService.SAUVEGARDE_FINANCES + EXTENSION_BASE_ZIP;
    public static final String PREFIXE_SAUVEGARDE_AUTO =
            ConfigurationFinancesService.SAUVEGARDE_FINANCES + "-auto-";
    private static final DateTimeFormatter FORMAT_HORODATAGE =
            DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");
    private final AgroalDataSource dataSource;
    private final EntityManager em;
    private final EntityManagerFactory emf;
    private final ConfigurationFinancesService configurationFinancesService;

    public ServiceSauvegardeH2(final AgroalDataSource dataSource, final EntityManager em,
                               final EntityManagerFactory emf,
                               final ConfigurationFinancesService configurationFinancesService) {
        this.dataSource = Objects.requireNonNull(dataSource, "dataSource ne doit pas être null");
        this.em = em;
        this.emf = emf;
        this.configurationFinancesService = configurationFinancesService;
    }

    /**
     * Exécute une sauvegarde ZIP automatique dans dossierSauvegardes
     * puis conserve uniquement les {@link ConfigurationFinancesService#MAX_SAUVEGARDES_AUTO}
     * plus récentes.
     */
    public Path sauvegarderAutoZipAvecRotation() throws SQLException, IOException {
        final Path dossierSauvegardes = configurationFinancesService.dossierSauvegardes();
        final Path dossierNormalise = dossierSauvegardes.toAbsolutePath().normalize();
        Files.createDirectories(dossierNormalise);

        final String horodatage =
                LocalDateTime.now(Clock.systemDefaultZone()).format(FORMAT_HORODATAGE);
        final Path cible =
                dossierNormalise.resolve(PREFIXE_SAUVEGARDE_AUTO + horodatage + EXTENSION_BASE_ZIP);

        final Path fichierCree = exporterBackupZip(cible);
        purgerSauvegardesAuto(dossierNormalise);
        return fichierCree;
    }

    public Path exporterBackupZip(final Path fichierZipCible) throws SQLException, IOException {
        Objects.requireNonNull(fichierZipCible, "fichierZipCible ne doit pas être null");

        final Path normalise = fichierZipCible.toAbsolutePath().normalize();
        final Path dossierParent = normalise.getParent();
        if (dossierParent != null) {
            Files.createDirectories(dossierParent);
        }

        final String cheminZip = normalise.toString().replace("'", "''");
        final String sql = "BACKUP TO '" + cheminZip + "'";

        try (final Connection conn = dataSource.getConnection();
             final Statement stmt = conn.createStatement()) {
            stmt.execute(sql);
        }

        return normalise;
    }

    private void purgerSauvegardesAuto(final Path dossier) throws IOException {
        final List<Path> fichiers;
        try (final var stream = Files.list(dossier)) {
            fichiers = stream.filter(Files::isRegularFile).filter(p -> {
                        final String nom = p.getFileName().toString();
                        return nom.startsWith(ServiceSauvegardeH2.PREFIXE_SAUVEGARDE_AUTO) &&
                                nom.endsWith(ServiceSauvegardeH2.EXTENSION_BASE_ZIP);
                    })
                    // yyyy-MM-dd_HH-mm-ss se trie chronologiquement par ordre alphabétique
                    .sorted(Comparator.comparing(Path::getFileName).reversed()).toList();
        }

        for (int i = configurationFinancesService.getMaxBackups(); i < fichiers.size(); i++) {
            Files.deleteIfExists(fichiers.get(i));
        }
    }

    public Path exporterScriptSql(final Path fichierSqlCible) throws SQLException, IOException {
        Objects.requireNonNull(fichierSqlCible, "fichierSqlCible ne doit pas être null");

        final Path normalise = fichierSqlCible.toAbsolutePath().normalize();
        final Path dossierParent = normalise.getParent();
        if (dossierParent != null) {
            Files.createDirectories(dossierParent);
        }

        final String cheminSql = normalise.toString().replace("'", "''");
        final String sql = "SCRIPT TO '" + cheminSql + "'";

        try (final Connection conn = dataSource.getConnection();
             final Statement stmt = conn.createStatement()) {
            stmt.execute(sql);
        }

        return normalise;
    }

    @ActivateRequestContext
    public void importerScriptSql(final Path fichierSql) throws SQLException {
        Objects.requireNonNull(fichierSql, "fichierSql ne doit pas être null");

        final Path normalise = fichierSql.toAbsolutePath().normalize();
        if (!Files.isRegularFile(normalise)) {
            throw new IllegalArgumentException("Fichier SQL introuvable : " + normalise);
        }

        final String cheminSql = normalise.toString().replace("'", "''");
        final String sql = "RUNSCRIPT FROM '" + cheminSql + "'";

        try (final Connection conn = dataSource.getConnection();
             final Statement stmt = conn.createStatement()) {
            stmt.execute("DROP ALL OBJECTS");
            stmt.execute(sql);
        }
        em.clear();
        final Cache cache = emf.getCache();
        if (cache != null) {
            cache.evictAll();
        }
    }

    public Path construireCheminSql(final File fichierChoisi, final Path dossierRepli) {
        return construireCheminAvecExtension(fichierChoisi, dossierRepli, EXTENSION_BASE_SQL);
    }

    private Path construireCheminAvecExtension(final File fichierChoisi, final Path dossierRepli,
                                               final String extension) {
        Objects.requireNonNull(fichierChoisi, "fichierChoisi ne doit pas être null");
        final Path normalise = fichierChoisi.toPath().toAbsolutePath().normalize();
        final Path baseRepli = dossierRepli != null ? dossierRepli.toAbsolutePath().normalize() :
                configurationFinancesService.dossierSauvegardes();
        final Path parent = normalise.getParent() != null ? normalise.getParent() : baseRepli;

        String nom = normalise.getFileName().toString().trim();
        if (nom.toLowerCase().endsWith(extension.toLowerCase())) {
            nom = nom.substring(0, nom.length() - extension.length()).trim();
        }
        final String nomPropre =
                nom.isBlank() ? ConfigurationFinancesService.SAUVEGARDE_FINANCES : nom;
        return parent.resolve(nomPropre + extension).normalize();
    }

    public Path construireCheminZip(final File fichierChoisi, final Path dossierRepli) {
        return construireCheminAvecExtension(fichierChoisi, dossierRepli, EXTENSION_BASE_ZIP);
    }
}