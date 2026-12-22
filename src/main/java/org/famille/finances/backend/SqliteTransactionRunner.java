package org.famille.finances.backend;

import android.database.sqlite.SQLiteDatabase;

import org.famille.finances.metier.TransactionRunner;

import java.util.Objects;
import java.util.function.Supplier;

public class SqliteTransactionRunner implements TransactionRunner {
    private final SQLiteDatabase db;

    public SqliteTransactionRunner(final SQLiteDatabase db) {
        this.db = Objects.requireNonNull(db);
    }

    @Override
    public <T> T inTransaction(final Supplier<T> work) {
        db.beginTransaction();
        try {
            final T result = work.get();
            db.setTransactionSuccessful();
            return result;
        } finally {
            db.endTransaction();
        }
    }
}