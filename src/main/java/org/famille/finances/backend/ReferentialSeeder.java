package org.famille.finances.backend;

import io.quarkus.runtime.StartupEvent;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;
import org.famille.finances.backend.nature.NatureRepository;
import org.famille.finances.configuration.ConfigurationFinancesService;

@ApplicationScoped
public class ReferentialSeeder {

    private static final String INSERT_INTO = "insert into natureentity (id, libelle) values (";
    private final NatureRepository natureRepository;
    private final EntityManager em;

    public ReferentialSeeder(final NatureRepository natureRepository, final EntityManager em) {
        this.natureRepository = natureRepository;
        this.em = em;
    }


    @Transactional
    public void seed(@Observes final StartupEvent event) {
        if (natureRepository.findById(1L) == null) {

            em.createNativeQuery(INSERT_INTO + ConfigurationFinancesService.ID_SOLDE_OPERATION +
                            ", 'SOLDE DE DEBUT DE MOIS')")
                    .asStatement().execute();
            em.createNativeQuery(
                            INSERT_INTO + ConfigurationFinancesService.ID_PEREQUATION_OPERATION +
                                    ", 'PEREQUATION')")
                    .asStatement().execute();
            em.createNativeQuery(INSERT_INTO + ConfigurationFinancesService.ID_INTERETS_OPERATION +
                            ", 'INTERETS')")
                    .asStatement().execute();
            em.createNativeQuery(INSERT_INTO + ConfigurationFinancesService.ID_VIREMENT_OPERATION +
                            ", 'VIREMENT')")
                    .asStatement().execute();

            em.createNativeQuery(
                            "ALTER SEQUENCE natureentity_seq RESTART WITH " + (
                                    ConfigurationFinancesService.ID_VIREMENT_OPERATION + 1))
                    .asStatement().execute();
        }
    }
}
