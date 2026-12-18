package org.famille.finances.backend.compte;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.TreeMap;
import org.famille.finances.metier.dto.Compte;
import org.famille.finances.metier.dto.TauxInteret;
import org.famille.finances.metier.dto.TypeCompte;

public final class CompteRepository {
    private final SQLiteOpenHelper dbHelper;

    public CompteRepository(final Context context, final String dbName, final int version) {
        this.dbHelper = new SQLiteOpenHelper(context.getApplicationContext(), dbName, null, version) {
            @Override
            public void onCreate(final SQLiteDatabase db) {
                // Schéma géré à l'import du snapshot PC ou via migrations dédiées
            }

            @Override
            public void onUpgrade(final SQLiteDatabase db, final int oldVersion, final int newVersion) {
                // À compléter selon ta stratégie de snapshot / migration
            }
        };
    }

    public Optional<Compte> recupererCompte(final long id) {
        final SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.rawQuery(
                "SELECT id, nom, balance_initial, date_debut, type FROM compte WHERE id = ?",
                new String[]{String.valueOf(id)}
        )) {
            if (!c.moveToFirst()) {
                return Optional.empty();
            }
            return Optional.of(mapCompte(db, c));
        }
    }

    public List<Compte> listerComptes() {
        final SQLiteDatabase db = dbHelper.getReadableDatabase();
        final List<Compte> comptes = new ArrayList<>();
        try (Cursor c = db.rawQuery(
                "SELECT id, nom, balance_initial, date_debut, type FROM compte ORDER BY nom ASC",
                null
        )) {
            while (c.moveToNext()) {
                comptes.add(mapCompte(db, c));
            }
        }
        return comptes;
    }

    private Compte mapCompte(final SQLiteDatabase db, final Cursor c) {
        final long id = c.getLong(0);
        final String nom = c.getString(1);
        final BigDecimal balanceInitial = new BigDecimal(c.getString(2));
        final LocalDate dateDebut = LocalDate.parse(c.getString(3));
        final TypeCompte type = TypeCompte.valueOf(c.getString(4));
        final TreeMap<LocalDate, TauxInteret> tauxMap = chargerTaux(db, id);

        return new Compte(id, nom, balanceInitial, dateDebut, type, tauxMap);
    }

    private TreeMap<LocalDate, TauxInteret> chargerTaux(final SQLiteDatabase db, final long compteId) {
        final TreeMap<LocalDate, TauxInteret> map = new TreeMap<>();
        try (Cursor c = db.rawQuery(
                "SELECT id, id_compte, date_taux, taux FROM taux_interet WHERE id_compte = ? ORDER BY date_taux ASC",
                new String[]{String.valueOf(compteId)}
        )) {
            while (c.moveToNext()) {
                final long id = c.getLong(0);
                final long idCompte = c.getLong(1);
                final LocalDate dateTaux = LocalDate.parse(c.getString(2));
                final BigDecimal taux = new BigDecimal(c.getString(3));
                map.put(dateTaux, new TauxInteret(id, idCompte, dateTaux, taux));
            }
        }
        return map;
    }
}