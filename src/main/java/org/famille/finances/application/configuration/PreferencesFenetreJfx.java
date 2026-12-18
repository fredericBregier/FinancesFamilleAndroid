package org.famille.finances.application.configuration;

import javafx.stage.Screen;
import javafx.stage.Stage;

import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

public final class PreferencesFenetreJfx {

    private static final double LARGEUR_DEFAUT = 1200.0;
    private static final double HAUTEUR_DEFAUT = 800.0;
    private static final double LARGEUR_MIN = 400.0;
    private static final double HAUTEUR_MIN = 300.0;

    private PreferencesFenetreJfx() {
    }

    public static void restaurerTaille(final Stage stage, final String cleFenetre) {
        final Preferences prefs =
                Preferences.userNodeForPackage(PreferencesFenetreJfx.class).node(cleFenetre);

        final double largeur = prefs.getDouble("width", LARGEUR_DEFAUT);
        final double hauteur = prefs.getDouble("height", HAUTEUR_DEFAUT);

        final double maxLargeurEcran = Screen.getPrimary().getVisualBounds().getWidth();
        final double maxHauteurEcran = Screen.getPrimary().getVisualBounds().getHeight();

        final double largeurValide = Math.clamp(largeur, LARGEUR_MIN, maxLargeurEcran);
        final double hauteurValide =
                Math.clamp(hauteur, HAUTEUR_MIN, Math.max(maxHauteurEcran, HAUTEUR_MIN));

        stage.setWidth(largeurValide);
        stage.setHeight(hauteurValide);
    }

    public static void sauvegarderTaille(final Stage stage, final String cleFenetre) {
        if (stage == null || stage.isIconified() || stage.isMaximized()) {
            return;
        }
        final double largeur = stage.getWidth();
        final double hauteur = stage.getHeight();
        if (Double.isNaN(largeur) || Double.isNaN(hauteur) || largeur < LARGEUR_MIN ||
                hauteur < HAUTEUR_MIN) {
            return;
        }

        final Preferences prefs =
                Preferences.userNodeForPackage(PreferencesFenetreJfx.class).node(cleFenetre);
        prefs.putDouble("width", largeur);
        prefs.putDouble("height", hauteur);
        try {
            prefs.flush();
        } catch (final BackingStoreException _) {
            // Ignore si le magasin de préférences n'est pas accessible
        }
    }
}