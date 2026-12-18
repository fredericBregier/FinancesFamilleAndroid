package org.famille.finances.configuration;

import io.quarkus.logging.Log;
import io.quarkus.runtime.LaunchMode;
import io.quarkus.runtime.Quarkus;
import jakarta.enterprise.context.ApplicationScoped;
import javafx.application.Platform;
import javafx.stage.Stage;
import org.famille.finances.application.MainApp;
import org.famille.finances.application.configuration.PreferencesFenetreJfx;
import org.famille.finances.configuration.ConfigurationFinancesService;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;

@ApplicationScoped
public class RedemarrageApplicationService {
    private final ConfigurationFinancesService configurationFinancesService;
    private final AtomicBoolean redemarrageEnCours = new AtomicBoolean(false);

    public RedemarrageApplicationService(
            final ConfigurationFinancesService configurationFinancesService) {
        this.configurationFinancesService = configurationFinancesService;
    }

    public void redemarrerApplication(final Stage primaryStage) {
        if (!redemarrageEnCours.compareAndSet(false, true)) {
            return;
        }

        Platform.runLater(() -> {
            try {
                if (primaryStage != null) {
                    PreferencesFenetreJfx.sauvegarderTaille(primaryStage, MainApp.MAIN_WINDOW);
                    primaryStage.hide();
                }

                if (peutRedemarrerAutomatiquement()) {
                    lancerNouveauProcessus();
                } else {
                    Log.warn("Redémarrage automatique désactivé hors LaunchMode.NORMAL.");
                }
            } catch (final Exception e) {
                Log.error("Échec lors de la préparation du redémarrage", e);
            } finally {
                Quarkus.asyncExit();
            }
        });
    }

    public boolean peutRedemarrerAutomatiquement() {
        return LaunchMode.current() == LaunchMode.NORMAL;
    }

    private void lancerNouveauProcessus() throws IOException {
        final Path racineTravail = configurationFinancesService.racineApplication();
        final ProcessHandle.Info info = ProcessHandle.current().info();
        final Optional<String[]> argumentsOpt = info.arguments();

        final ProcessBuilder pb;
        if (argumentsOpt.isPresent() && argumentsOpt.get().length > 0) {
            pb = new ProcessBuilder(argumentsOpt.get());
        } else {
            final String commande = info.command()
                    .orElseThrow(() -> new IOException("Commande du processus introuvable."));
            pb = new ProcessBuilder(List.of(commande));
        }

        if (racineTravail != null && racineTravail.toFile().isDirectory()) {
            pb.directory(racineTravail.toFile());

        }
        Log.warnf("Lancement %s Racine %s", pb.command(), pb.directory());
        pb.inheritIO();
        pb.start();
    }
}