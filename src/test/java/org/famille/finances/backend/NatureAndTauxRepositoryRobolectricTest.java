package org.famille.finances.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.famille.finances.backend.compte.CompteRepository;
import org.famille.finances.backend.compte.TauxRepository;
import org.famille.finances.backend.nature.NatureRepository;
import org.famille.finances.configuration.ConfigurationFinancesService;
import org.famille.finances.metier.dto.Compte;
import org.famille.finances.metier.dto.Nature;
import org.famille.finances.metier.dto.TauxInteret;
import org.famille.finances.metier.dto.TypeCompte;
import org.junit.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.TreeMap;

public class NatureAndTauxRepositoryRobolectricTest extends RobolectricSqliteTestBase {

    @Test
    public void natureRepository_crudEtProtectionNaturesTechniques() {
        final NatureRepository repo = new NatureRepository(db);

        assertThatThrownBy(
                () -> repo.supprimerNature(ConfigurationFinancesService.ID_VIREMENT_OPERATION))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(
                () -> repo.mettreAJourNature(ConfigurationFinancesService.ID_INTERETS_OPERATION,
                        "X"))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> repo.creerNature("  "))
                .isInstanceOf(IllegalArgumentException.class);

        final Nature created = repo.creerNature(" Santé ");
        assertThat(created.libelle()).isEqualTo("Santé");
        assertThat(repo.listNatures()).extracting(Nature::id).contains(created.id());

        repo.mettreAJourNature(created.id(), "Santé & Sport");
        repo.supprimerNature(created.id());
        assertThat(repo.listNatures()).extracting(Nature::id).doesNotContain(created.id());
    }

    @Test
    public void tauxRepository_crudEtGroupementParCompte() {
        final CompteRepository compteRepo = new CompteRepository(db);
        final Compte c = compteRepo.creerCompte(new Compte(
                0L, "Livret A", new BigDecimal("1000.00"),
                LocalDate.of(2025, 1, 1), TypeCompte.LIVRET, new TreeMap<>()));

        final TauxRepository tauxRepo = new TauxRepository(db);
        final TauxInteret t1 =
                tauxRepo.creerTaux(c.id(), LocalDate.of(2025, 1, 1), new BigDecimal("3.00"));
        tauxRepo.mettreAJourTaux(t1.id(), LocalDate.of(2025, 2, 1), new BigDecimal("2.40"));

        assertThat(tauxRepo.recupererTaux(t1.id())).isPresent();
        assertThat(tauxRepo.chargerTousGroupesParCompte()).containsKey(c.id());

        tauxRepo.supprimerTaux(t1.id());
        assertThatThrownBy(
                () -> tauxRepo.mettreAJourTaux(t1.id(), LocalDate.of(2025, 2, 1), BigDecimal.ONE))
                .isInstanceOf(IllegalArgumentException.class);
    }
}