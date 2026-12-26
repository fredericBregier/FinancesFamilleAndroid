package org.famille.finances.metier.usecase;

import org.famille.finances.configuration.ConfigurationFinancesService;
import org.famille.finances.metier.dto.Compte;
import org.famille.finances.metier.dto.Nature;
import org.famille.finances.metier.dto.OperationAffichage;
import org.famille.finances.metier.dto.Perequation;
import org.famille.finances.metier.dto.TypeTransaction;
import org.famille.finances.metier.proxy.MetierInterface;

import java.math.BigDecimal;
import java.time.Month;
import java.time.YearMonth;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

public class StatistiquesDepensesNatureService {
    private static final String LIBELLE_SANS_NATURE = "Sans nature";
    private final CalculParMois calculParMois;
    private final MetierInterface metierInterface;
    private final Map<CleCache, Map<String, BigDecimal>> cache = new ConcurrentHashMap<>();

    public StatistiquesDepensesNatureService(final CalculParMois calculParMois,
                                             final MetierInterface metierInterface) {
        this.calculParMois = calculParMois;
        this.metierInterface = metierInterface;
    }

    /**
     * Calcule les dépenses annuelles agrégées par libellé de nature.
     *
     * @param annee            année cible (ex. 2026)
     * @param compte           compte cible, ou {@code null} pour agréger tous les comptes
     * @param exclureVirements true pour ignorer les opérations de virement (nature 4 ou
     *                         transferId non nul)
     */
    public Map<String, BigDecimal> calculerDepensesAnnuellesParNature(final int annee,
                                                                      final Compte compte,
                                                                      final boolean exclureVirements) {
        final List<Compte> tousLesComptes = metierInterface.listerComptes();
        final Map<Long, String> libellesNatures = metierInterface.listerNatures().stream()
                .collect(Collectors.toMap(Nature::id, Nature::libelle));
        final CleCache cle =
                (compte != null) ? CleCache.pourCompte(annee, compte.id(), exclureVirements) :
                        CleCache.pourTousComptes(annee, exclureVirements);

        final Map<String, BigDecimal> enCache = cache.get(cle);
        if (enCache != null) {
            return enCache;
        }

        final List<Compte> comptesCibles;
        if (compte != null) {
            comptesCibles = List.of(compte);
        } else {
            comptesCibles = (tousLesComptes != null) ? tousLesComptes : List.of();
        }

        final Map<String, BigDecimal> totaux = new HashMap<>();

        for (final Compte c : comptesCibles) {
            if (c == null) {
                continue;
            }
            for (int moisNum = Month.JANUARY.getValue(); moisNum <= Month.DECEMBER.getValue();
                 moisNum++) {
                final YearMonth mois = YearMonth.of(annee, moisNum);
                final Perequation fake =
                        new Perequation(-1, -1, mois.atDay(1).minusDays(1), BigDecimal.ZERO, "Fake",
                                TypeTransaction.PEREQUATION, true);
                final List<OperationAffichage> operations =
                        calculParMois.genererListeOperationsMois(c.id(), mois.atDay(1), fake);
                if (operations == null || operations.isEmpty()) {
                    continue;
                }

                final Map<String, BigDecimal> totauxMois =
                        operations.stream().filter(Objects::nonNull)
                                .filter(op -> estDepenseAComptabiliser(op, exclureVirements))
                                .collect(Collectors.groupingBy(
                                        op -> resoudreLibelleNature(op, libellesNatures),
                                        Collectors.mapping(op -> op.montant().abs(),
                                                Collectors.reducing(BigDecimal.ZERO,
                                                        BigDecimal::add))));

                totauxMois.forEach((nature, somme) -> totaux.merge(nature, somme, BigDecimal::add));
            }
        }

        final Map<String, BigDecimal> resultatImmuable =
                Collections.unmodifiableMap(new HashMap<>(totaux));
        cache.put(cle, resultatImmuable);
        return resultatImmuable;
    }

    private boolean estDepenseAComptabiliser(final OperationAffichage op,
                                             final boolean exclureVirements) {
        // Adapte au type de l'opération (ex. TypeOperation.DEPENSE ou montant négatif)
        if (!op.typeTransaction().equals(TypeTransaction.DEPENSE)) {
            return false;
        }
        final boolean estVirementTechnique = op.virement() != null &&
                op.idNature() == ConfigurationFinancesService.ID_VIREMENT_OPERATION;
        if (exclureVirements && estVirementTechnique) {
            return false;
        }
        return op.montant() != null && op.montant().compareTo(BigDecimal.ZERO) != 0;
    }

    private String resoudreLibelleNature(final OperationAffichage op,
                                         final Map<Long, String> libellesNatures) {
        if (libellesNatures != null) {
            final String libelle = libellesNatures.get(op.idNature());
            if (libelle != null && !libelle.isBlank()) {
                return libelle;
            }
        }
        return LIBELLE_SANS_NATURE;
    }

    /**
     * Invalide les entrées liées à un compte (et toutes les entrées "tous comptes").
     */
    public void invaliderCacheCompte(final long idCompte) {
        cache.keySet().removeIf(cle -> cle.idCompte() == null || cle.idCompte() == idCompte);
    }

    /**
     * Vide intégralement le cache (ex. après un import JSON complet).
     */
    public void viderCache() {
        cache.clear();
    }

    private record CleCache(int annee, Long idCompte, boolean exclureVirements) {
        static CleCache pourCompte(final int annee, final long idCompte,
                                   final boolean exclureVirements) {
            return new CleCache(annee, idCompte, exclureVirements);
        }

        static CleCache pourTousComptes(final int annee, final boolean exclureVirements) {
            return new CleCache(annee, null, exclureVirements);
        }
    }
}