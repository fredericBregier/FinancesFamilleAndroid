package org.famille.finances.backend.perequation;

import android.database.sqlite.SQLiteDatabase;

import org.famille.finances.backend.SqliteSchemaInitializer;
import org.famille.finances.backend.compte.CompteRepository;
import org.famille.finances.configuration.ConfigurationFinancesService;
import org.famille.finances.metier.dto.Compte;
import org.famille.finances.metier.dto.Perequation;
import org.famille.finances.metier.dto.TypeCompte;
import org.famille.finances.metier.dto.TypeTransaction;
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
public class PerequationRepositoryTest {

    private SQLiteDatabase db;
    private PerequationRepository repo;
    private long compteId;

    @Before
    public void setUp() {
        db = SQLiteDatabase.create(null);
        SqliteSchemaInitializer.INSTANCE.ensureInitialized(db);
        final CompteRepository compteRepo = new CompteRepository(db);
        repo = new PerequationRepository(db);
        compteId = compteRepo.creerCompte(new Compte(0L, "Courant", BigDecimal.ZERO,
                LocalDate.of(2025, 1, 1), TypeCompte.COURANT, new TreeMap<>())).id();
    }

    @After
    public void tearDown() {
        if (db != null && db.isOpen()) {
            db.close();
        }
    }

    @Test
    public void crudPerequationEtInteret() {
        final Perequation p = new Perequation(0L, compteId, LocalDate.of(2025, 3, 1),
                new BigDecimal("1234.567"), "Ajustement", TypeTransaction.PEREQUATION, false);
        final Perequation created = repo.ajouterPerequationOuInteret(p);
        assertThat(created.id()).isGreaterThan(0L);
        assertThat(created.montantReel()).isEqualByComparingTo("1234.57");

        final Perequation modifie = new Perequation(created.id(), compteId,
                LocalDate.of(2025, 3, 1), new BigDecimal("2000.00"),
                "Ajustement 2", TypeTransaction.PEREQUATION, true);
        repo.updatePerequationOuInteret(modifie);

        final Optional<Perequation> dernier = repo.dernierPerequationAvantDate(
                compteId, LocalDate.of(2025, 4, 1), Optional.of(Boolean.TRUE));
        assertThat(dernier).isPresent();
        assertThat(dernier.get().montantReel()).isEqualByComparingTo("2000.00");

        final List<Perequation> plage = repo.listerPerequationsPlage(
                compteId, LocalDate.of(2025, 1, 1), LocalDate.of(2025, 12, 31));
        assertThat(plage).hasSize(1);

        assertThat(repo.listerPerequationsPourNature(
                ConfigurationFinancesService.ID_PEREQUATION_OPERATION)).isEmpty();
        assertThat(repo.listerPerequationsPourCompte(
                compteId, LocalDate.of(2025, 1, 1), LocalDate.of(2025, 12, 31),
                Optional.of(Boolean.TRUE))).hasSize(1);

        final int efface = repo.effacerPerequationOuInteret(created.id());
        assertThat(efface).isEqualTo(1);
    }

    @Test
    public void interets_ajoutRechercheEtSuppression() {
        repo.ajouterPerequationOuInteret(new Perequation(
                0L, compteId, LocalDate.of(2025, 6, 30), new BigDecimal("15.00"),
                "Interets", TypeTransaction.INTERET, true));

        assertThat(repo.interetADate(compteId, LocalDate.of(2025, 6, 30))).isPresent();
        assertThat(repo.listerInteretsPlage(
                compteId, LocalDate.of(2025, 1, 1), LocalDate.of(2025, 12, 31))).hasSize(1);

        assertThat(repo.effacerInterets(compteId, LocalDate.of(2025, 6, 1))).isEqualTo(1);
        assertThat(repo.interetADate(compteId, LocalDate.of(2025, 6, 30))).isEmpty();
    }
}
