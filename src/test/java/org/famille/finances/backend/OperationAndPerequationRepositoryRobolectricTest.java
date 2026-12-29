package org.famille.finances.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.famille.finances.backend.compte.CompteRepository;
import org.famille.finances.backend.operation.OperationRepository;
import org.famille.finances.backend.perequation.PerequationRepository;
import org.famille.finances.configuration.ConfigurationFinancesService;
import org.famille.finances.metier.dto.Compte;
import org.famille.finances.metier.dto.Operation;
import org.famille.finances.metier.dto.Perequation;
import org.famille.finances.metier.dto.TypeCompte;
import org.famille.finances.metier.dto.TypeFrequence;
import org.famille.finances.metier.dto.TypeTransaction;
import org.junit.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;

public class OperationAndPerequationRepositoryRobolectricTest extends RobolectricSqliteTestBase {

    @Test
    public void operationRepository_crudPlageVirementEtSuppression() {
        final Compte compte = new CompteRepository(db).creerCompte(new Compte(
                0L, "Courant", BigDecimal.ZERO, LocalDate.of(2025, 1, 1),
                TypeCompte.COURANT, new TreeMap<>()));
        final OperationRepository repo = new OperationRepository(db);
        final UUID vir = UUID.randomUUID();

        final Operation op1 = repo.creerOperation(new Operation(
                0L, compte.id(), ConfigurationFinancesService.ID_VIREMENT_OPERATION,
                "Virement", new BigDecimal("150.555"), TypeTransaction.DEPENSE,
                TypeFrequence.UNIQUE, 1, LocalDate.of(2025, 3, 10), null, vir));
        assertThat(op1.montant()).isEqualByComparingTo("150.56");
        assertThat(repo.recupereVirement(vir)).hasSize(1);
        assertThat(repo.recupererOperationsPlage(
                compte.id(), LocalDate.of(2025, 3, 1), LocalDate.of(2025, 3, 31))).hasSize(1);

        final Operation maj = new Operation(
                op1.id(), compte.id(), ConfigurationFinancesService.ID_VIREMENT_OPERATION,
                "Virement maj", new BigDecimal("200.00"), TypeTransaction.DEPENSE,
                TypeFrequence.MENSUEL, 1, LocalDate.of(2025, 3, 10), null, vir);
        repo.updateOperation(maj);
        assertThat(repo.recupererOperationsADate(compte.id(), LocalDate.of(2025, 4, 10))).hasSize(
                1);

        assertThat(repo.removeOperation(op1.id())).isEqualTo(1);
        assertThatThrownBy(() -> repo.updateOperation(maj)).isInstanceOf(
                NoSuchElementException.class);
    }

    @Test
    public void perequationRepository_crudRechercheEtPurge() {
        final Compte compte = new CompteRepository(db).creerCompte(new Compte(
                0L, "Livret", BigDecimal.ZERO, LocalDate.of(2025, 1, 1),
                TypeCompte.LIVRET, new TreeMap<>()));
        final PerequationRepository repo = new PerequationRepository(db);

        final Perequation pAuto = repo.ajouterPerequationOuInteret(new Perequation(
                0L, compte.id(), LocalDate.of(2025, 1, 31), new BigDecimal("10.00"),
                "Intérêts", TypeTransaction.INTERET, true));
        final Perequation pManuel = repo.ajouterPerequationOuInteret(new Perequation(
                0L, compte.id(), LocalDate.of(2025, 1, 15), new BigDecimal("1000.00"),
                "Pointage", TypeTransaction.PEREQUATION, false));

        assertThat(repo.interetADate(compte.id(), LocalDate.of(2025, 1, 31))).isPresent();
        assertThat(repo.dernierPerequationAvantDate(
                compte.id(), LocalDate.of(2025, 2, 1), Optional.of(false)))
                .get().extracting(Perequation::id).isEqualTo(pManuel.id());

        repo.updatePerequationOuInteret(new Perequation(
                pAuto.id(), compte.id(), pAuto.date(), new BigDecimal("12.00"),
                "Intérêts maj", TypeTransaction.INTERET, true));
        assertThat(repo.effacerInterets(compte.id(), LocalDate.of(2025, 1, 1))).isEqualTo(1);
        assertThat(repo.effacerPerequationOuInteret(pManuel.id())).isEqualTo(1);
    }
}