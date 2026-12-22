package org.famille.finances.metier;

import java.util.function.Supplier;

@FunctionalInterface
public interface TransactionRunner {
    <T> T inTransaction(Supplier<T> work);

    default void runInTransaction(final Runnable work) {
        inTransaction(() -> {
            work.run();
            return null;
        });
    }
}
