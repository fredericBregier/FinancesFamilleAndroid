package org.famille.finances.backend.compte;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import org.famille.finances.metier.dto.Compte;
import org.famille.finances.metier.dto.TauxInteret;
import org.famille.finances.metier.dto.TypeCompte;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

public final class CompteRepository {
    private final SQLiteDatabase db;
    private final TauxRepository tauxRepository;

    public CompteRepository(final SQLiteDatabase db) {
        this.db = db;
        this.tauxRepository = new TauxRepository(db);
    }

    private static TypeCompte parseTypeCompte(final Cursor c, final int colIndex) {
        if (c.isNull(colIndex)) {
            return null;
        }
        final String raw = c.getString(colIndex).trim();
        final TypeCompte[] values = TypeCompte.values();
        try {
            final int ordinal = Integer.parseInt(raw);
            if (ordinal >= 0 && ordinal < values.length) {
                return values[ordinal];
            }
        } catch (final NumberFormatException ignored) {
            // Nom d'enum textuel
        }
        return TypeCompte.valueOf(raw);
    }

    public TauxInteret creerTaux(final long idCompte, final LocalDate dateTaux,
                                 final BigDecimal taux) {
        return tauxRepository.creerTaux(idCompte, dateTaux, taux);
    }

    public void mettreAJourTaux(final long id, final LocalDate dateTaux, final BigDecimal taux) {
        tauxRepository.mettreAJourTaux(id, dateTaux, taux);
    }

    public void supprimerTaux(final long id) {
        tauxRepository.supprimerTaux(id);
    }

    public Optional<Compte> recupererCompte(final long id) {
        try (final Cursor c = db.rawQuery(
                "SELECT id, nom, balanceInitial, dateDebut, type FROM CompteEntity WHERE id = ?",
                new String[]{String.valueOf(id)})) {
            if (!c.moveToFirst()) {
                return Optional.empty();
            }
            final CompteEntity entity = mapEntity(c);
            final TreeMap<LocalDate, TauxInteret> tauxMap =
                    tauxRepository.tauxInterets(entity.getId());
            return Optional.of(entity.toDto(tauxMap));
        }
    }

    public List<Compte> listerComptes() {
        final Map<Long, TreeMap<LocalDate, TauxInteret>> tauxParCompte =
                tauxRepository.chargerTousGroupesParCompte();

        final List<Compte> comptes = new ArrayList<>();
        try (final Cursor c = db.rawQuery(
                "SELECT id, nom, balanceInitial, dateDebut, type FROM CompteEntity ORDER BY nom " +
                        "ASC", null)) {
            while (c.moveToNext()) {
                final CompteEntity entity = mapEntity(c);
                final TreeMap<LocalDate, TauxInteret> tauxMap =
                        tauxParCompte.getOrDefault(entity.getId(), new TreeMap<>());
                comptes.add(entity.toDto(tauxMap));
            }
        }
        return comptes;
    }

    private CompteEntity mapEntity(final Cursor c) {
        final long id = c.getLong(0);
        final String nom = c.isNull(1) ? "" : c.getString(1);
        final BigDecimal balanceInitial =
                c.isNull(2) ? BigDecimal.ZERO : new BigDecimal(c.getString(2));
        final LocalDate dateDebut = c.isNull(3) ? null : LocalDate.parse(c.getString(3));
        final TypeCompte type = parseTypeCompte(c, 4);

        return new CompteEntity().setId(id).setNom(nom).setBalanceInitial(balanceInitial)
                .setDateDebut(dateDebut).setType(type);
    }

    public Compte creerCompte(final Compte compte) {
        final String nom = compte.nom() == null ? "" : compte.nom().trim();
        if (nom.isEmpty()) {
            throw new IllegalArgumentException("Le nom du compte est obligatoire");
        }
        final android.content.ContentValues values = new android.content.ContentValues();
        values.put("nom", nom);
        values.put("balanceInitial",
                compte.balanceInitial() != null ? compte.balanceInitial().toPlainString() : "0");
        values.put("dateDebut", compte.dateDebut() != null ? compte.dateDebut().toString() : null);
        values.put("type", compte.type() != null ? compte.type().ordinal() : 0);
        final long id = db.insertOrThrow("CompteEntity", null, values);
        return recupererCompte(id).orElseThrow();
    }

    public void mettreAJourCompte(final Compte compte) {
        final String nom = compte.nom() == null ? "" : compte.nom().trim();
        if (nom.isEmpty()) {
            throw new IllegalArgumentException("Le nom du compte est obligatoire");
        }
        final android.content.ContentValues values = new android.content.ContentValues();
        values.put("nom", nom);
        values.put("balanceInitial",
                compte.balanceInitial() != null ? compte.balanceInitial().toPlainString() : "0");
        values.put("dateDebut", compte.dateDebut() != null ? compte.dateDebut().toString() : null);
        values.put("type", compte.type() != null ? compte.type().ordinal() : 0);
        db.update("CompteEntity", values, "id = ?", new String[]{String.valueOf(compte.id())});
    }

    public void supprimerCompte(final long id) {
        db.delete("TauxEntity", "idcompte = ?", new String[]{String.valueOf(id)});
        db.delete("PerequationEntity", "idcompte = ?", new String[]{String.valueOf(id)});
        db.delete("OperationEntity", "idcompte = ?", new String[]{String.valueOf(id)});
        db.delete("CompteEntity", "id = ?", new String[]{String.valueOf(id)});
    }
}