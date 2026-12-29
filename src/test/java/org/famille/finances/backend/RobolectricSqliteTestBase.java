package org.famille.finances.backend;

import android.database.sqlite.SQLiteDatabase;

import org.junit.After;
import org.junit.Before;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public abstract class RobolectricSqliteTestBase {

    protected SQLiteDatabase db;

    @Before
    public void setUpDb() {
        db = SQLiteDatabase.create(null);
        SqliteSchemaInitializer.INSTANCE.ensureInitialized(db);
    }

    @After
    public void tearDownDb() {
        if (db != null && db.isOpen()) {
            db.close();
        }
    }
}