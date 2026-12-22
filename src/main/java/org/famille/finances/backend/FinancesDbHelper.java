package org.famille.finances.backend;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

public final class FinancesDbHelper extends SQLiteOpenHelper {

    public static final String DB_NAME = "finances.db";
    public static final int DB_VERSION = 1;

    public FinancesDbHelper(final Context context) {
        super(context.getApplicationContext(), DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onCreate(final SQLiteDatabase db) {
        // Si la base est issue d'un snapshot / import JSON, le schéma est déjà créé
        // ou géré par ton module d'import.
    }

    @Override
    public void onUpgrade(final SQLiteDatabase db, final int oldVersion, final int newVersion) {
        // À gérer si tu fais des migrations incrémentales en place.
    }

    @Override
    public void onConfigure(final SQLiteDatabase db) {
        super.onConfigure(db);
        db.setForeignKeyConstraintsEnabled(true);
    }
}