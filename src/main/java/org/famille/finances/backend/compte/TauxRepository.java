package org.famille.finances.backend.compte;

import io.quarkus.hibernate.orm.panache.PanacheRepository;
import io.quarkus.panache.common.Sort;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import org.famille.finances.metier.dto.TauxInteret;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.TreeMap;
import java.util.stream.Collectors;

@ApplicationScoped
public class TauxRepository implements PanacheRepository<TauxEntity> {

    @Transactional
    public TreeMap<LocalDate, TauxInteret> tauxInterets(final long idCompte) {
        final List<TauxEntity> liste = list("idCompte", Sort.ascending("dateTaux"), idCompte);
        return liste.stream().collect(Collectors.toMap(TauxEntity::getDateTaux,
                t -> new TauxInteret(t.getId(), t.getIdCompte(), t.getDateTaux(), t.getTaux()),
                (o1, o2) -> o2, TreeMap::new));
    }

    @Transactional
    public void updateTaux(final TauxInteret interet) {
        final TauxEntity tauxEntity =
                findByIdOptional(interet.id()).orElseThrow().setDateTaux(interet.dateTaux())
                        .setIdCompte(interet.idCompte()).setTaux(interet.taux());
        persist(tauxEntity);
    }

    @Transactional
    public TauxInteret creerTauxInterets(final long id_compte, final LocalDate date,
                                         final BigDecimal tauxInteret) {
        final TauxEntity tauxEntity = new TauxEntity();
        tauxEntity.setDateTaux(date).setTaux(tauxInteret).setIdCompte(id_compte);
        persist(tauxEntity);
        return new TauxInteret(tauxEntity.getId(), id_compte, date, tauxInteret);
    }

    @Transactional
    public void deleteTauxInterets(final long idCompte) {
        delete("idCompte", idCompte);
    }
}
