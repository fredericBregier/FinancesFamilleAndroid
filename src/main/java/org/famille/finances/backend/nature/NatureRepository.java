package org.famille.finances.backend.nature;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import org.famille.finances.configuration.ConfigurationFinancesService;
import org.famille.finances.metier.dto.Nature;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class NatureRepository {
    private final SQLiteDatabase db;

    public NatureRepository(final SQLiteDatabase db) {
        this.db = db;
    }

    public List<Nature> listNatures() {
        return listAllNatures().stream()
                .filter(n -> n.id() != ConfigurationFinancesService.ID_SOLDE_OPERATION &&
                        n.id() != ConfigurationFinancesService.ID_INTERETS_OPERATION).toList();
    }

    public List<Nature> listAllNatures() {
        final List<Nature> natures = new ArrayList<>();
        try (final Cursor c = db.rawQuery(
                "SELECT id, libelle FROM NatureEntity ORDER BY libelle ASC", null)) {
            while (c.moveToNext()) {
                natures.add(mapEntity(c).toDto());
            }
        }
        return natures;
    }

    public Optional<Nature> findById(final long id) {
        try (final Cursor c = db.rawQuery("SELECT id, libelle FROM NatureEntity WHERE id = ?",
                new String[]{String.valueOf(id)})) {
            if (!c.moveToFirst()) {
                return Optional.empty();
            }
            return Optional.of(mapEntity(c).toDto());
        }
    }

    private NatureEntity mapEntity(final Cursor c) {
        final long id = c.getLong(0);
        final String libelle = c.isNull(1) ? "" : c.getString(1);
        return new NatureEntity().setId(id).setLibelle(libelle);
    }

    public Nature creerNature(final String libelle) {
        final String propre = libelle == null ? "" : libelle.trim();
        if (propre.isEmpty()) {
            throw new IllegalArgumentException("Le libellé de nature est obligatoire");
        }
        final android.content.ContentValues values = new android.content.ContentValues();
        values.put("libelle", propre);
        final long id = db.insertOrThrow("NatureEntity", null, values);
        return new Nature(id, propre);
    }

    public void mettreAJourNature(final long id, final String libelle) {
        verifierNatureModifiable(id);
        final String propre = libelle == null ? "" : libelle.trim();
        if (propre.isEmpty()) {
            throw new IllegalArgumentException("Le libellé de nature est obligatoire");
        }
        final android.content.ContentValues values = new android.content.ContentValues();
        values.put("libelle", propre);
        db.update("NatureEntity", values, "id = ?", new String[]{String.valueOf(id)});
    }

    public void supprimerNature(final long id) {
        verifierNatureModifiable(id);
        db.delete("NatureEntity", "id = ?", new String[]{String.valueOf(id)});
    }

    private static void verifierNatureModifiable(final long id) {
        if (id == ConfigurationFinancesService.ID_SOLDE_OPERATION
                || id == ConfigurationFinancesService.ID_PEREQUATION_OPERATION
                || id == ConfigurationFinancesService.ID_INTERETS_OPERATION
                || id == ConfigurationFinancesService.ID_VIREMENT_OPERATION) {
            throw new IllegalStateException("Nature technique protégée");
        }
    }
}