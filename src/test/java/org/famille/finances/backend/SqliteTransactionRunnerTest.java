package org.famille.finances.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import android.database.sqlite.SQLiteDatabase;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class SqliteTransactionRunnerTest {

    @Mock
    private SQLiteDatabase db;

    private SqliteTransactionRunner runner;

    @Before
    public void setUp() {
        MockitoAnnotations.openMocks(this);
        runner = new SqliteTransactionRunner(db);
    }

    @Test
    public void inTransaction_succesMarqueTransactionReussieEtTermine() {
        final String result = runner.inTransaction(() -> "ok");

        assertThat(result).isEqualTo("ok");
        final InOrder order = inOrder(db);
        order.verify(db).beginTransaction();
        order.verify(db).setTransactionSuccessful();
        order.verify(db).endTransaction();
    }

    @Test
    public void inTransaction_exceptionNeMarquePasReussieMaisTermine() {
        assertThatThrownBy(() -> runner.inTransaction(() -> {
            throw new IllegalStateException("boom");
        })).isInstanceOf(IllegalStateException.class).hasMessage("boom");

        verify(db).beginTransaction();
        verify(db, never()).setTransactionSuccessful();
        verify(db).endTransaction();
    }

    @Test
    public void financesContainer_initEtAccesServicesSousRobolectric() {
        FinancesContainer.init(org.robolectric.RuntimeEnvironment.getApplication(), db);
        final FinancesContainer container = FinancesContainer.getInstance();

        assertThat(container.configStore()).isNotNull();
        assertThat(container.configurationService()).isNotNull();
        assertThat(container.metierInterface()).isNotNull();
        assertThat(container.transactionRunner()).isNotNull();
        assertThat(container.calculParMois()).isNotNull();
    }
}
