package org.famille.finances.backend.perequation;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import org.famille.finances.configuration.ConfigurationFinancesService;
import org.famille.finances.metier.dto.Perequation;
import org.famille.finances.metier.dto.TypeTransaction;
import org.famille.finances.metier.outils.GestionEuros;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class PerequationRepository {
    private static final String TABLE = "PerequationEntity";
    private static final String COLONNES =
            "id, idcompte, date, montantReel, libelle, type, isAutomatique";

    private final SQLiteDatabase db;

    public PerequationRepository(final SQLiteDatabase db) {
        this.db = db;
    }

    private static TypeTransaction parseTypeTransaction(final Cursor c, final int colIndex) {
        if (c.isNull(colIndex)) {
            return null;
        }
        final String raw = c.getString(colIndex).trim();
        final TypeTransaction[] values = TypeTransaction.values();
        try {
            final int ordinal = Integer.parseInt(raw);
            if (ordinal >= 0 && ordinal < values.length) {
                return values[ordinal];
            }
        } catch (final NumberFormatException ignored) {
            // Valeur textuelle
        }
        for (final TypeTransaction val : values) {
            if (val.name().equalsIgnoreCase(raw)) {
                return val;
            }
        }
        return TypeTransaction.PEREQUATION;
    }

    public Perequation ajouterPerequationOuInteret(final Perequation perequation) {
        final BigDecimal montantArrondi = perequation.montantReel() == null ? BigDecimal.ZERO :
                GestionEuros.arrondirEuros(perequation.montantReel());

        final ContentValues values = new ContentValues();
        values.put("idcompte", perequation.idCompte());
        values.put("date", perequation.date().toString());
        values.put("montantReel", montantArrondi.toPlainString());
        values.put("libelle", perequation.libelle());
        values.put("type", perequation.type() == null ? null : perequation.type().ordinal());
        values.put("isAutomatique", perequation.isAutomatique() ? 1 : 0);

        final long newId;
        db.beginTransaction();
        try {
            newId = db.insertOrThrow(TABLE, null, values);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }

        return new Perequation(newId, perequation.idCompte(), perequation.date(), montantArrondi,
                perequation.libelle(), perequation.type(), perequation.isAutomatique());
    }

    public int effacerPerequationsOuInterets(final long idCompte) {
        db.beginTransaction();
        try {
            final int deleted =
                    db.delete(TABLE, "idcompte = ?", new String[]{String.valueOf(idCompte)});
            db.setTransactionSuccessful();
            return deleted;
        } finally {
            db.endTransaction();
        }
    }

    public int effacerPerequationOuInteret(final long id) {
        db.beginTransaction();
        try {
            final int deleted = db.delete(TABLE, "id = ?", new String[]{String.valueOf(id)});
            db.setTransactionSuccessful();
            return deleted;
        } finally {
            db.endTransaction();
        }
    }

    public void updatePerequationOuInteret(final Perequation perequation) {
        final BigDecimal montantArrondi = perequation.montantReel() == null ? BigDecimal.ZERO :
                GestionEuros.arrondirEuros(perequation.montantReel());

        final ContentValues values = new ContentValues();
        values.put("idcompte", perequation.idCompte());
        values.put("date", perequation.date() == null ? null : perequation.date().toString());
        values.put("montantReel", montantArrondi.toPlainString());
        values.put("libelle", perequation.libelle());
        values.put("type", perequation.type() == null ? null : perequation.type().ordinal());
        values.put("isAutomatique", perequation.isAutomatique() ? 1 : 0);

        db.beginTransaction();
        try {
            final int updated = db.update(TABLE, values, "id = ?",
                    new String[]{String.valueOf(perequation.id())});
            if (updated == 0) {
                throw new java.util.NoSuchElementException(
                        "Perequation introuvable : " + perequation.id());
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    public Perequation enregistrerAjustementAutomatique(final long idCompte, final LocalDate date,
                                                        final BigDecimal montantReel,
                                                        final String libelle) {
        return ajouterPerequationOuInteret(new Perequation(0L, idCompte, date, montantReel, libelle,
                TypeTransaction.PEREQUATION, true));
    }

    public Perequation enregistrerInteretAutomatique(final long idCompte, final LocalDate date,
                                                     final BigDecimal montantReel,
                                                     final String libelle) {
        return ajouterPerequationOuInteret(
                new Perequation(0L, idCompte, date, montantReel, libelle, TypeTransaction.INTERET,
                        true));
    }

    public int effacerPerequationsOuInterets(final long idCompte, final LocalDate debut) {
        db.beginTransaction();
        try {
            final int deleted = db.delete(TABLE, "idcompte = ? AND date >= ? AND isAutomatique = 1",
                    new String[]{String.valueOf(idCompte), debut.toString()});
            db.setTransactionSuccessful();
            return deleted;
        } finally {
            db.endTransaction();
        }
    }

    public int effacerInterets(final long idCompte, final LocalDate debut) {
        db.beginTransaction();
        try {
            final int deleted = db.delete(TABLE,
                    "idcompte = ? AND date >= ? AND type IN (?, ?) AND isAutomatique = 1",
                    new String[]{String.valueOf(idCompte), debut.toString(),
                            TypeTransaction.INTERET.name(),
                            String.valueOf(TypeTransaction.INTERET.ordinal())});
            db.setTransactionSuccessful();
            return deleted;
        } finally {
            db.endTransaction();
        }
    }

    public Optional<Perequation> dernierPerequationAvantDate(final long idCompte,
                                                             final LocalDate dateLimite,
                                                             final Optional<Boolean> automaticOpt) {
        final StringBuilder sql = new StringBuilder("SELECT " + COLONNES + " FROM " + TABLE +
                " WHERE idcompte = ? AND date <= ? AND type IN (?, ?)");
        final List<String> args = new ArrayList<>();
        args.add(String.valueOf(idCompte));
        args.add(dateLimite.toString());
        args.add(TypeTransaction.PEREQUATION.name());
        args.add(String.valueOf(TypeTransaction.PEREQUATION.ordinal()));

        if (automaticOpt.isPresent()) {
            sql.append(" AND isAutomatique = ?");
            args.add(automaticOpt.get() ? "1" : "0");
        }
        sql.append(" ORDER BY date DESC LIMIT 1");

        try (final Cursor c = db.rawQuery(sql.toString(), args.toArray(new String[0]))) {
            if (!c.moveToFirst()) {
                return Optional.empty();
            }
            return Optional.of(mapPerequation(c));
        }
    }

    public Optional<Perequation> perequationADate(final long idCompte,
                                                  final LocalDate dateCourante) {
        return trouverParDateEtType(idCompte, dateCourante, TypeTransaction.PEREQUATION);
    }

    public Optional<Perequation> interetADate(final long idCompte, final LocalDate dateCourante) {
        return trouverParDateEtType(idCompte, dateCourante, TypeTransaction.INTERET);
    }

    public List<Perequation> listerPerequationsPourNature(final long idNature,
                                                          final LocalDate debutIntervalle,
                                                          final LocalDate finIntervalle) {
        final TypeTransaction type =
                idNature == ConfigurationFinancesService.ID_INTERETS_OPERATION ?
                        TypeTransaction.INTERET : TypeTransaction.PEREQUATION;

        final String sql = "SELECT " + COLONNES + " FROM " + TABLE +
                " WHERE type IN (?, ?) AND date >= ? AND date <= ? AND isAutomatique = 0 " +
                "ORDER BY date ASC";
        return lireListe(sql, new String[]{type.name(), String.valueOf(type.ordinal()),
                debutIntervalle.toString(), finIntervalle.toString()});
    }

    public List<Perequation> listerPerequationsPourNature(final long idNature) {
        final TypeTransaction type =
                idNature == ConfigurationFinancesService.ID_INTERETS_OPERATION ?
                        TypeTransaction.INTERET : TypeTransaction.PEREQUATION;

        final String sql = "SELECT " + COLONNES + " FROM " + TABLE +
                " WHERE type IN (?, ?) AND isAutomatique = 0 " + "ORDER BY date ASC";
        return lireListe(sql, new String[]{type.name(), String.valueOf(type.ordinal())});
    }


    public List<Perequation> listerInteretsPlage(final long idCompte,
                                                 final LocalDate dateDebut,
                                                 final LocalDate dateFinInclusive) {
        final String sql = "SELECT " + COLONNES + " FROM " + TABLE +
                " WHERE idcompte = ? AND type IN (?, ?) AND date >= ? AND date <= ? ORDER BY date" +
                " ASC";
        final String[] args = new String[]{
                String.valueOf(idCompte),
                TypeTransaction.INTERET.name(),
                String.valueOf(TypeTransaction.INTERET.ordinal()),
                dateDebut.toString(),
                dateFinInclusive.toString()
        };
        return lireListe(sql, args);
    }

    public List<Perequation> listerPerequationsPlage(final long idCompte,
                                                     final LocalDate dateDebut,
                                                     final LocalDate dateFinInclusive) {
        final String sql = "SELECT " + COLONNES + " FROM " + TABLE +
                " WHERE idcompte = ? AND type IN (?, ?) AND date >= ? AND date <= ? ORDER BY date" +
                " ASC";
        final String[] args = new String[]{
                String.valueOf(idCompte),
                TypeTransaction.PEREQUATION.name(),
                String.valueOf(TypeTransaction.PEREQUATION.ordinal()),
                dateDebut.toString(),
                dateFinInclusive.toString()
        };
        return lireListe(sql, args);
    }

    public List<Perequation> listerPerequationsPourCompte(final long idCompte,
                                                          final LocalDate debutIntervalle,
                                                          final LocalDate finIntervalle,
                                                          final Optional<Boolean> automaticOpt) {
        final StringBuilder sql = new StringBuilder("SELECT " + COLONNES + " FROM " + TABLE +
                " WHERE type IN (?, ?) AND date >= ? AND date <= ? AND idcompte = ?");
        final List<String> args = new ArrayList<>();
        args.add(TypeTransaction.PEREQUATION.name());
        args.add(String.valueOf(TypeTransaction.PEREQUATION.ordinal()));
        args.add(debutIntervalle.toString());
        args.add(finIntervalle.toString());
        args.add(String.valueOf(idCompte));

        if (automaticOpt.isPresent()) {
            sql.append(" AND isAutomatique = ?");
            args.add(automaticOpt.get() ? "1" : "0");
        }
        sql.append(" ORDER BY date ASC");

        return lireListe(sql.toString(), args.toArray(new String[0]));
    }

    private Optional<Perequation> trouverParDateEtType(final long idCompte, final LocalDate date,
                                                       final TypeTransaction type) {
        final String sql = "SELECT " + COLONNES + " FROM " + TABLE +
                " WHERE idcompte = ? AND date = ? AND type IN (?, ?) " +
                "ORDER BY date DESC LIMIT 1";
        try (final Cursor c = db.rawQuery(sql,
                new String[]{String.valueOf(idCompte), date.toString(), type.name(),
                        String.valueOf(type.ordinal())})) {
            if (!c.moveToFirst()) {
                return Optional.empty();
            }
            return Optional.of(mapPerequation(c));
        }
    }

    private List<Perequation> lireListe(final String sql, final String[] args) {
        final List<Perequation> result = new ArrayList<>();
        try (final Cursor c = db.rawQuery(sql, args)) {
            while (c.moveToNext()) {
                result.add(mapPerequation(c));
            }
        }
        return result;
    }

    private Perequation mapPerequation(final Cursor c) {
        final long id = c.getLong(0);
        final long idCompte = c.getLong(1);
        final LocalDate date = c.isNull(2) ? null : LocalDate.parse(c.getString(2));
        final BigDecimal montantReel =
                c.isNull(3) ? BigDecimal.ZERO : new BigDecimal(c.getString(3));
        final String libelle = c.isNull(4) ? "" : c.getString(4);
        final TypeTransaction type = parseTypeTransaction(c, 5);
        final boolean isAutomatique = !c.isNull(6) && c.getInt(6) != 0;

        return new Perequation(id, idCompte, date, montantReel, libelle, type, isAutomatique);
    }
}