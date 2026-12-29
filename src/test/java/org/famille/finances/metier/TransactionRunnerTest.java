package org.famille.finances.metier;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.Test;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;

public class TransactionRunnerTest {

    @Test
    public void runInTransaction_executeLeRunnableViaInTransaction() {
        final AtomicBoolean inTxCalled = new AtomicBoolean(false);
        final AtomicBoolean workExecuted = new AtomicBoolean(false);

        final TransactionRunner runner = new TransactionRunner() {
            @Override
            public <T> T inTransaction(final Supplier<T> work) {
                inTxCalled.set(true);
                return work.get();
            }
        };

        runner.runInTransaction(() -> workExecuted.set(true));

        assertThat(inTxCalled.get()).isTrue();
        assertThat(workExecuted.get()).isTrue();
    }
}
