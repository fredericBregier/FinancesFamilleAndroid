package org.famille.finances.backend.compte;

import static org.assertj.core.api.Assertions.assertThat;

import android.database.sqlite.SQLiteDatabase;

import org.famille.finances.backend.SqliteSchemaInitializer;
import org.famille.finances.metier.dto.Compte;
import org.famille.finances.metier.dto.TauxInteret;
import org.famille.finances.metier.dto.TypeCompte;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class TauxRepositoryTest {

    private SQLiteDatabase db;
    private CompteRepository compteRepo;
    private TauxRepository repo;
    private long compteId;

    @Before
    public void setUp() {
        db = SQLiteDatabase.create(null);
        SqliteSchemaInitializer.INSTANCE.ensureInitialized(db);
        compteRepo = new CompteRepository(db);
        repo = new TauxRepository(db);
        compteId = compteRepo.creerCompte(new Compte(0L, "Livret A", BigDecimal.ZERO,
                LocalDate.of(2025, 1, 1), TypeCompte.LIVRET, new TreeMap<>())).id();
    }

    @After
    public void tearDown() {
        if (db != null && db.isOpen()) {
            db.close();
        }
    }

    @Test
    public void crudCompletEtGroupementParCompte() {
        final TauxInteret t1 = repo.creerTaux(compteId, LocalDate.of(2025, 1, 1),
                new BigDecimal("3.00"));
        final TauxInteret t2 = repo.creerTaux(compteId, LocalDate.of(2025, 7, 1),
                new BigDecimal("2.40"));

        final Optional<TauxInteret> recup = repo.recupererTaux(t1.id());
        assertThat(recup).isPresent();
        assertThat(recup.get().taux()).isEqualByComparingTo("3.00");

        final List<TauxEntity> entities = repo.listerEntitiesParCompte(compteId);
        assertThat(entities).hasSize(2);

        final TreeMap<LocalDate, TauxInteret> map = repo.tauxInterets(compteId);
        assertThat(map).containsKeys(LocalDate.of(2025, 1, 1), LocalDate.of(2025, 7, 1));

        final Map<Long, TreeMap<LocalDate, TauxInteret>> groupes =
                repo.chargerTousGroupesParCompte();
        assertThat(groupes).containsKey(compteId);
        assertThat(groupes.get(compteId)).hasSize(2);

        repo.mettreAJourTaux(t2.id(), LocalDate.of(2025, 8, 1), new BigDecimal("2.25"));
        assertThat(repo.recupererTaux(t2.id()).get().taux()).isEqualByComparingTo("2.25");

        repo.supprimerTaux(t1.id());
        assertThat(repo.recupererTaux(t1.id())).isEmpty();
    }

    @Test
    public void recupererTaux_inexistantRetourneEmpty() {
        assertThat(repo.recupererTaux(99999L)).isEmpty();
    }
}
