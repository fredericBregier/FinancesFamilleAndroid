package org.famille.finances.backend.nature;

import io.quarkus.hibernate.orm.panache.PanacheRepository;
import io.quarkus.panache.common.Sort;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import org.famille.finances.configuration.ConfigurationFinancesService;
import org.famille.finances.metier.dto.Nature;

import java.util.List;

@ApplicationScoped
public class NatureRepository implements PanacheRepository<NatureEntity> {

    @Transactional
    public Nature creerNature(final String libelle) {
        final NatureEntity natureEntity = new NatureEntity().setLibelle(libelle);
        persist(natureEntity);
        return new Nature(natureEntity.getId(), natureEntity.getLibelle());
    }

    @Transactional
    public List<Nature> listNatures() {
        return listAll(Sort.ascending("libelle")).stream()
                .filter(n -> n.id != ConfigurationFinancesService.ID_SOLDE_OPERATION &&
                        n.id != ConfigurationFinancesService.ID_INTERETS_OPERATION)
                .map(n -> new Nature(n.getId(), n.getLibelle())).toList();
    }

    @Transactional
    public List<Nature> listAllNatures() {
        return listAll(Sort.ascending("libelle")).stream()
                .map(n -> new Nature(n.getId(), n.getLibelle())).toList();
    }

    @Transactional
    public void updateNature(final Nature nature) {
        final NatureEntity natureEntity =
                findByIdOptional(nature.id()).orElseThrow().setLibelle(nature.libelle());
        persist(natureEntity);
    }

    @Transactional
    public void deleteNature(final Nature nature) {
        deleteById(nature.id());
    }
}
