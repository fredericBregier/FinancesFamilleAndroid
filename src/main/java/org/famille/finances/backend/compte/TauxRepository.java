package org.famille.finances.backend.compte;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import org.famille.finances.metier.dto.TauxInteret;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;

public final class TauxRepository {
    private final SQLiteDatabase db;

    public TauxRepository(final SQLiteDatabase db) {
        this.db = db;
    }

    public TreeMap<LocalDate, TauxInteret> tauxInterets(final long idCompte) {
        final TreeMap<LocalDate, TauxInteret> map = new TreeMap<>();
        for (final TauxEntity entity : listerEntitiesParCompte(idCompte)) {
            map.put(entity.getDateTaux(), entity.toDto());
        }
        return map;
    }

    public List<TauxEntity> listerEntitiesParCompte(final long idCompte) {
        final List<TauxEntity> result = new ArrayList<>();
        try (final Cursor c = db.rawQuery(
                "SELECT id, idcompte, dateTaux, taux FROM TauxEntity WHERE idcompte = ? ORDER BY " +
                        "dateTaux ASC", new String[]{String.valueOf(idCompte)})) {
            while (c.moveToNext()) {
                if (c.isNull(2) || c.isNull(3)) {
                    continue;
                }
                result.add(new TauxEntity().setId(c.getLong(0)).setIdCompte(c.getLong(1))
                        .setDateTaux(LocalDate.parse(c.getString(2)))
                        .setTaux(new BigDecimal(c.getString(3))));
            }
        }
        return result;
    }

    public Map<Long, TreeMap<LocalDate, TauxInteret>> chargerTousGroupesParCompte() {
        final Map<Long, TreeMap<LocalDate, TauxInteret>> parCompte = new HashMap<>();
        try (final Cursor c = db.rawQuery(
                "SELECT id, idcompte, dateTaux, taux FROM TauxEntity ORDER BY idcompte ASC, " +
                        "dateTaux ASC", null)) {
            while (c.moveToNext()) {
                if (c.isNull(2) || c.isNull(3)) {
                    continue;
                }
                final TauxEntity entity =
                        new TauxEntity().setId(c.getLong(0)).setIdCompte(c.getLong(1))
                                .setDateTaux(LocalDate.parse(c.getString(2)))
                                .setTaux(new BigDecimal(c.getString(3)));
                parCompte.computeIfAbsent(entity.getIdCompte(), k -> new TreeMap<>())
                        .put(entity.getDateTaux(), entity.toDto());
            }
        }
        return parCompte;
    }

    public Optional<TauxInteret> recupererTaux(final long id) {
        try (final Cursor c = db.rawQuery(
                "SELECT id, idcompte, dateTaux, taux FROM TauxEntity WHERE id = ?",
                new String[]{String.valueOf(id)})) {
            if (!c.moveToFirst() || c.isNull(2) || c.isNull(3)) {
                return Optional.empty();
            }
            return Optional.of(new TauxEntity()
                    .setId(c.getLong(0))
                    .setIdCompte(c.getLong(1))
                    .setDateTaux(LocalDate.parse(c.getString(2)))
                    .setTaux(new BigDecimal(c.getString(3)))
                    .toDto());
        }
    }

    public TauxInteret creerTaux(final long idCompte, final LocalDate dateTaux,
                                 final BigDecimal taux) {
        Objects.requireNonNull(dateTaux, "La date du taux est obligatoire");
        Objects.requireNonNull(taux, "Le taux est obligatoire");
        final ContentValues values = new ContentValues();
        values.put("idcompte", idCompte);
        values.put("dateTaux", dateTaux.toString());
        values.put("taux", taux.toPlainString());
        final long id = db.insertOrThrow("TauxEntity", null, values);
        return recupererTaux(id).orElseThrow();
    }

    public void mettreAJourTaux(final long id, final LocalDate dateTaux, final BigDecimal taux) {
        Objects.requireNonNull(dateTaux, "La date du taux est obligatoire");
        Objects.requireNonNull(taux, "Le taux est obligatoire");
        final ContentValues values = new ContentValues();
        values.put("dateTaux", dateTaux.toString());
        values.put("taux", taux.toPlainString());
        final int updated =
                db.update("TauxEntity", values, "id = ?", new String[]{String.valueOf(id)});
        if (updated == 0) {
            throw new IllegalArgumentException("Taux introuvable : " + id);
        }
    }

    public void supprimerTaux(final long id) {
        db.delete("TauxEntity", "id = ?", new String[]{String.valueOf(id)});
    }
}
