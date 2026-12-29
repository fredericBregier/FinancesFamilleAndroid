package org.famille.finances.backend.compte;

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
import java.util.Optional;
import java.util.TreeMap;

import static org.assertj.core.api.Assertions.assertThat;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class CompteRepositoryTest {

    private SQLiteDatabase db;
    private CompteRepository repo;

    @Before
    public void setUp() {
        db = SQLiteDatabase.create(null);
        SqliteSchemaInitializer.INSTANCE.ensureInitialized(db);
        repo = new CompteRepository(db);
    }

    @After
    public void tearDown() {
        if (db != null && db.isOpen()) {
            db.close();
        }
    }

    @Test
    public void creerEtRecupererCompte_retourneCompteAvecTaux() {
        final Compte input = new Compte(0L, "Livret A", new BigDecimal("1000.50"),
                LocalDate.of(2025, 1, 1), TypeCompte.LIVRET, new TreeMap<>());

        final Compte created = repo.creerCompte(input);
        assertThat(created.id()).isGreaterThan(0L);
        assertThat(created.nom()).isEqualTo("Livret A");
        assertThat(created.type()).isEqualTo(TypeCompte.LIVRET);

        final TauxInteret taux = repo.creerTaux(created.id(), LocalDate.of(2025, 2, 1),
                new BigDecimal("2.40"));
        assertThat(taux.id()).isGreaterThan(0L);

        final Optional<Compte> fetched = repo.recupererCompte(created.id());
        assertThat(fetched).isPresent();
        assertThat(fetched.get().nom()).isEqualTo("Livret A");
        assertThat(fetched.get().tauxInterets()).hasSize(1);
        assertThat(fetched.get().tauxInterets().firstEntry().getValue().taux())
                .isEqualByComparingTo("2.40");
    }

    @Test
    public void recupererCompte_inexistantRetourneEmpty() {
        assertThat(repo.recupererCompte(99999L)).isEmpty();
    }

    @Test
    public void listerComptes_triesParNomAscendant() {
        repo.creerCompte(new Compte(0L, "Zeta", BigDecimal.ZERO,
                LocalDate.of(2025, 1, 1), TypeCompte.COURANT, new TreeMap<>()));
        repo.creerCompte(new Compte(0L, "Alpha", BigDecimal.TEN,
                LocalDate.of(2025, 1, 1), TypeCompte.COURANT, new TreeMap<>()));

        final List<Compte> comptes = repo.listerComptes();
        assertThat(comptes).extracting(Compte::nom).containsExactly("Alpha", "Zeta");
    }

    @Test
    public void mettreAJourEtSupprimerCompte() {
        final Compte created = repo.creerCompte(new Compte(0L, "Initial", BigDecimal.ZERO,
                LocalDate.of(2025, 1, 1), TypeCompte.COURANT, new TreeMap<>()));

        final Compte modifie = new Compte(created.id(), "Modifie", new BigDecimal("500.00"),
                LocalDate.of(2025, 3, 1), TypeCompte.LIVRET, new TreeMap<>());
        repo.mettreAJourCompte(modifie);

        final Optional<Compte> fetched = repo.recupererCompte(created.id());
        assertThat(fetched).isPresent();
        assertThat(fetched.get().nom()).isEqualTo("Modifie");
        assertThat(fetched.get().balanceInitial()).isEqualByComparingTo("500.00");

        repo.supprimerCompte(created.id());
        assertThat(repo.recupererCompte(created.id())).isEmpty();
    }

    @Test
    public void mettreAJourEtSupprimerTaux_delegueAuTauxRepository() {
        final Compte created = repo.creerCompte(new Compte(0L, "Livret", BigDecimal.ZERO,
                LocalDate.of(2025, 1, 1), TypeCompte.LIVRET, new TreeMap<>()));
        final TauxInteret taux = repo.creerTaux(created.id(), LocalDate.of(2025, 1, 1),
                new BigDecimal("3.00"));

        repo.mettreAJourTaux(taux.id(), LocalDate.of(2025, 6, 1), new BigDecimal("2.50"));
        final Optional<Compte> updated = repo.recupererCompte(created.id());
        assertThat(updated).isPresent();
        assertThat(updated.get().tauxInterets()).containsKey(LocalDate.of(2025, 6, 1));
        assertThat(updated.get().tauxInterets().get(LocalDate.of(2025, 6, 1)).taux())
                .isEqualByComparingTo("2.50");

        repo.supprimerTaux(taux.id());
        assertThat(repo.recupererCompte(created.id()).get().tauxInterets()).isEmpty();
    }
}
