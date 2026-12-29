package org.famille.finances.backend.operation;

import android.database.sqlite.SQLiteDatabase;

import org.famille.finances.backend.SqliteSchemaInitializer;
import org.famille.finances.backend.compte.CompteRepository;
import org.famille.finances.backend.nature.NatureRepository;
import org.famille.finances.metier.dto.Compte;
import org.famille.finances.metier.dto.Nature;
import org.famille.finances.metier.dto.Operation;
import org.famille.finances.metier.dto.TypeCompte;
import org.famille.finances.metier.dto.TypeFrequence;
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
import java.util.TreeMap;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class OperationRepositoryTest {

    private SQLiteDatabase db;
    private OperationRepository repo;
    private long compteId;
    private long natureId;

    @Before
    public void setUp() {
        db = SQLiteDatabase.create(null);
        SqliteSchemaInitializer.INSTANCE.ensureInitialized(db);
        final CompteRepository compteRepo = new CompteRepository(db);
        final NatureRepository natureRepo = new NatureRepository(db);
        repo = new OperationRepository(db);

        compteId = compteRepo.creerCompte(new Compte(0L, "Courant", BigDecimal.ZERO,
                LocalDate.of(2025, 1, 1), TypeCompte.COURANT, new TreeMap<>())).id();
        natureId = natureRepo.creerNature("Courses").id();
    }

    @After
    public void tearDown() {
        if (db != null && db.isOpen()) {
            db.close();
        }
    }

    @Test
    public void crudOperationEtRequetesParNatureEtPlage() {
        final UUID virementId = UUID.randomUUID();
        final Operation op = new Operation(0L, compteId, natureId, "Loyer",
                new BigDecimal("800.00"), TypeTransaction.DEPENSE, TypeFrequence.MENSUEL,
                1, LocalDate.of(2025, 1, 1), null, virementId);

        final Operation created = repo.creerOperation(op);
        assertThat(created.id()).isGreaterThan(0L);

        final List<Operation> parNature = repo.listerOperationsPourNature(natureId);
        assertThat(parNature).hasSize(1);
        assertThat(parNature.get(0).label()).isEqualTo("Loyer");

        final List<Operation> parPlage = repo.recupererOperationsPlage(
                compteId, LocalDate.of(2025, 1, 1), LocalDate.of(2025, 2, 1));
        assertThat(parPlage).hasSize(1);

        final List<Operation> parVirement = repo.recupereVirement(virementId);
        assertThat(parVirement).hasSize(1);
        assertThat(repo.recupereVirement(null)).isEmpty();

        final Operation updated = new Operation(created.id(), compteId, natureId, "Loyer Modif",
                new BigDecimal("850.00"), TypeTransaction.DEPENSE, TypeFrequence.MENSUEL,
                1, LocalDate.of(2025, 1, 1), LocalDate.of(2025, 12, 31), virementId);
        repo.updateOperation(updated);

        final List<Operation> apresUpdate = repo.listerOperationsPourNature(
                natureId, LocalDate.of(2025, 1, 1), LocalDate.of(2025, 12, 31));
        assertThat(apresUpdate).extracting(Operation::label).containsExactly("Loyer Modif");

        final int deleted = repo.removeOperation(created.id());
        assertThat(deleted).isEqualTo(1);
        assertThat(repo.listerOperationsPourNature(natureId)).isEmpty();
    }

    @Test
    public void removeOperationsByNature_supprimeToutesLesOperationsDeLaNature() {
        repo.creerOperation(new Operation(0L, compteId, natureId, "Op1",
                new BigDecimal("10"), TypeTransaction.DEPENSE, TypeFrequence.UNIQUE,
                1, LocalDate.of(2025, 5, 10), null, null));
        repo.creerOperation(new Operation(0L, compteId, natureId, "Op2",
                new BigDecimal("20"), TypeTransaction.RECETTE, TypeFrequence.UNIQUE,
                1, LocalDate.of(2025, 5, 10), null, null));

        assertThat(repo.recupererOperationsADate(compteId, LocalDate.of(2025, 5, 10))).hasSize(2);
        final int removed = repo.removeOperationsByNature(natureId);
        assertThat(removed).isEqualTo(2);
        assertThat(repo.listerOperationsPourNature(natureId)).isEmpty();
    }
}
