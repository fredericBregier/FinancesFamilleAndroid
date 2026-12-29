package org.famille.finances.backend;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

public class AndroidJsonBackupPruneTest {

    @Rule
    public TemporaryFolder tempFolder = new TemporaryFolder();

    @Test
    public void pruneOldBackups_conserveLesPlusRecents() throws Exception {
        final File dir = tempFolder.newFolder("backups");
        final File f1 = createBackup(dir, "budget-auto-20250101-010000.json", 1000L);
        final File f2 = createBackup(dir, "budget-auto-20250102-010000.json", 2000L);
        final File f3 = createBackup(dir, "budget-auto-20250103-010000.json", 3000L);
        final File other = createBackup(dir, "autre.json", 4000L);

        final Method prune = AndroidJsonBackupManager.class
                .getDeclaredMethod("pruneOldBackups", File.class, int.class);
        prune.setAccessible(true);
        prune.invoke(AndroidJsonBackupManager.INSTANCE, dir, 2);

        assertThat(f1).doesNotExist();
        assertThat(f2).exists();
        assertThat(f3).exists();
        assertThat(other).exists();
    }

    private File createBackup(final File dir, final String name, final long lastModified)
            throws IOException {
        final File f = new File(dir, name);
        Files.write(f.toPath(), "{}".getBytes(StandardCharsets.UTF_8));
        f.setLastModified(lastModified);
        return f;
    }
}
