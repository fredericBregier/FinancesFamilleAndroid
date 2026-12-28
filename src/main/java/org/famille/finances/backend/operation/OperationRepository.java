package org.famille.finances.backend.operation;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import org.famille.finances.metier.dto.Operation;
import org.famille.finances.metier.dto.TypeFrequence;
import org.famille.finances.metier.dto.TypeTransaction;
import org.famille.finances.metier.outils.GestionEuros;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;

public final class OperationRepository {
    private static final String TABLE = "OperationEntity";
    private static final String COLONNES =
            "id, idcompte, idnature, label, montant, typeTransaction, typeFrequence, " +
                    "frequence, debut, fin, virement";
    private static final String ORDRE = "debut ASC, typeTransaction ASC";

    private final SQLiteDatabase db;

    public OperationRepository(final SQLiteDatabase db) {
        this.db = db;
    }

    private static <E extends Enum<E>> E parseEnum(final Cursor c, final int colIndex,
                                                   final E[] values, final E fallback) {
        if (c.isNull(colIndex)) {
            return null;
        }
        final String raw = c.getString(colIndex).trim();
        try {
            final int ordinal = Integer.parseInt(raw);
            if (ordinal >= 0 && ordinal < values.length) {
                return values[ordinal];
            }
        } catch (final NumberFormatException ignored) {
            // Valeur textuelle
        }
        for (final E val : values) {
            if (val.name().equalsIgnoreCase(raw)) {
                return val;
            }
        }
        return fallback;
    }

    public List<Operation> listerOperationsPourNature(final long idNature,
                                                      final LocalDate debutIntervalle,
                                                      final LocalDate finIntervalle) {
        final String uniqueName = TypeFrequence.UNIQUE.name();
        final String uniqueOrd = String.valueOf(TypeFrequence.UNIQUE.ordinal());
        final String sql = "SELECT " + COLONNES + " FROM " + TABLE + " WHERE idnature = ? AND (" +
                "(debut >= ? AND debut < ? AND typeFrequence IN (?, ?)) " +
                "OR (debut < ? AND (fin >= ? OR fin IS NULL) AND typeFrequence NOT IN (?, ?))" +
                ") ORDER BY " + ORDRE;
        final String[] args = new String[]{String.valueOf(idNature), debutIntervalle.toString(),
                finIntervalle.toString(), uniqueName, uniqueOrd, finIntervalle.toString(),
                debutIntervalle.toString(), uniqueName, uniqueOrd};
        return lireListe(sql, args);
    }

    public List<Operation> listerOperationsPourNature(final long idNature) {
        final String sql =
                "SELECT " + COLONNES + " FROM " + TABLE + " WHERE idnature = ? ORDER BY " + ORDRE;
        return lireListe(sql, new String[]{String.valueOf(idNature)});
    }


    public List<Operation> recupererOperationsPlage(final long idCompte,
                                                    final LocalDate dateDebut,
                                                    final LocalDate dateFinInclusive) {
        final String uniqueName = TypeFrequence.UNIQUE.name();
        final String uniqueOrd = String.valueOf(TypeFrequence.UNIQUE.ordinal());
        final String sql = "SELECT " + COLONNES + " FROM " + TABLE + " WHERE idcompte = ? AND (" +
                "(debut >= ? AND debut <= ? AND typeFrequence IN (?, ?)) " +
                "OR (debut <= ? AND (fin >= ? OR fin IS NULL) AND typeFrequence NOT IN (?, ?))" +
                ") ORDER BY " + ORDRE;
        final String[] args = new String[]{
                String.valueOf(idCompte),
                dateDebut.toString(),
                dateFinInclusive.toString(),
                uniqueName, uniqueOrd,
                dateFinInclusive.toString(),
                dateDebut.toString(),
                uniqueName, uniqueOrd
        };
        return lireListe(sql, args);
    }

    public List<Operation> recupererOperationsADate(final long idCompte, final LocalDate date) {
        final String uniqueName = TypeFrequence.UNIQUE.name();
        final String uniqueOrd = String.valueOf(TypeFrequence.UNIQUE.ordinal());
        final String sql = "SELECT " + COLONNES + " FROM " + TABLE + " WHERE idcompte = ? AND (" +
                "(debut = ? AND typeFrequence IN (?, ?)) " +
                "OR (debut <= ? AND (fin >= ? OR fin IS NULL) AND typeFrequence NOT IN (?, ?))" +
                ") ORDER BY " + ORDRE;
        final String[] args =
                new String[]{String.valueOf(idCompte), date.toString(), uniqueName, uniqueOrd,
                        date.toString(), date.toString(), uniqueName, uniqueOrd};
        return lireListe(sql, args).stream().filter(op -> op.activeACetteDate(date)).toList();
    }

    public Operation creerOperation(final Operation operation) {
        final ContentValues values = toContentValues(operation);
        final long newId;
        db.beginTransaction();
        try {
            newId = db.insertOrThrow(TABLE, null, values);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        return new Operation(newId, operation.idCompte(), operation.idNature(), operation.label(),
                GestionEuros.arrondirEuros(operation.montant()), operation.typeTransaction(),
                operation.typeFrequence(), operation.frequence(), operation.debut(),
                operation.fin(), operation.virement());
    }

    public void updateOperation(final Operation operation) {
        final ContentValues values = toContentValues(operation);
        db.beginTransaction();
        try {
            final int updated = db.update(TABLE, values, "id = ?",
                    new String[]{String.valueOf(operation.id())});
            if (updated == 0) {
                throw new NoSuchElementException("Operation introuvable : " + operation.id());
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    public List<Operation> recupereVirement(final UUID virement) {
        if (virement == null) {
            return List.of();
        }
        final String sql = "SELECT " + COLONNES + " FROM " + TABLE +
                " WHERE virement = ? ORDER BY typeTransaction ASC";
        return lireListe(sql, new String[]{virement.toString()});
    }

    public int removeOperations(final long compteId) {
        db.beginTransaction();
        try {
            final int deleted =
                    db.delete(TABLE, "idcompte = ?", new String[]{String.valueOf(compteId)});
            db.setTransactionSuccessful();
            return deleted;
        } finally {
            db.endTransaction();
        }
    }

    public int removeOperationsByNature(final long natureId) {
        db.beginTransaction();
        try {
            final int deleted =
                    db.delete(TABLE, "idnature = ?", new String[]{String.valueOf(natureId)});
            db.setTransactionSuccessful();
            return deleted;
        } finally {
            db.endTransaction();
        }
    }

    public int removeOperation(final long id) {
        db.beginTransaction();
        try {
            final int deleted = db.delete(TABLE, "id = ?", new String[]{String.valueOf(id)});
            db.setTransactionSuccessful();
            return deleted;
        } finally {
            db.endTransaction();
        }
    }

    private ContentValues toContentValues(final Operation operation) {
        final BigDecimal montantArrondi = operation.montant() == null ? BigDecimal.ZERO :
                GestionEuros.arrondirEuros(operation.montant());

        final ContentValues values = new ContentValues();
        values.put("idcompte", operation.idCompte());
        values.put("idnature", operation.idNature());
        values.put("label", operation.label());
        values.put("montant", montantArrondi.toPlainString());
        values.put("typeTransaction",
                operation.typeTransaction() == null ? null : operation.typeTransaction().ordinal());
        values.put("typeFrequence",
                operation.typeFrequence() == null ? null : operation.typeFrequence().ordinal());
        values.put("frequence", operation.frequence());
        values.put("debut", operation.debut() == null ? null : operation.debut().toString());
        values.put("fin", operation.fin() == null ? null : operation.fin().toString());
        values.put("virement",
                operation.virement() == null ? null : operation.virement().toString());
        return values;
    }

    private List<Operation> lireListe(final String sql, final String[] args) {
        final List<Operation> result = new ArrayList<>();
        try (final Cursor c = db.rawQuery(sql, args)) {
            while (c.moveToNext()) {
                result.add(mapOperation(c));
            }
        }
        return result;
    }

    private Operation mapOperation(final Cursor c) {
        final long id = c.getLong(0);
        final long idCompte = c.getLong(1);
        final long idNature = c.getLong(2);
        final String label = c.isNull(3) ? null : c.getString(3);
        final BigDecimal montant = c.isNull(4) ? BigDecimal.ZERO : new BigDecimal(c.getString(4));
        final TypeTransaction typeTransaction =
                parseEnum(c, 5, TypeTransaction.values(), TypeTransaction.DEPENSE);
        final TypeFrequence typeFrequence =
                parseEnum(c, 6, TypeFrequence.values(), TypeFrequence.UNIQUE);
        final int frequence = c.isNull(7) ? 0 : c.getInt(7);
        final LocalDate debut = c.isNull(8) ? null : LocalDate.parse(c.getString(8));
        final LocalDate fin = c.isNull(9) ? null : LocalDate.parse(c.getString(9));
        final UUID virement = c.isNull(10) ? null : UUID.fromString(c.getString(10));

        return new Operation(id, idCompte, idNature, label, montant, typeTransaction, typeFrequence,
                frequence, debut, fin, virement);
    }
}