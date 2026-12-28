package org.famille.finances.metier.proxy;

import android.database.sqlite.SQLiteDatabase;

import org.famille.finances.backend.compte.CompteRepository;
import org.famille.finances.backend.nature.NatureRepository;
import org.famille.finances.backend.operation.OperationRepository;
import org.famille.finances.backend.perequation.PerequationRepository;
import org.famille.finances.metier.dto.Compte;
import org.famille.finances.metier.dto.Nature;
import org.famille.finances.metier.dto.Operation;
import org.famille.finances.metier.dto.OperationAffichage;
import org.famille.finances.metier.dto.Perequation;
import org.famille.finances.metier.dto.TauxInteret;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public class MetierInterface {
    private static final Logger LOG = LoggerFactory.getLogger(MetierInterface.class);
    private static final long ID_EMPTY = -1L;

    private final CompteRepository compteRepository;
    private final NatureRepository natureRepository;
    private final PerequationRepository perequationRepository;
    private final OperationRepository operationRepository;

    public MetierInterface(final SQLiteDatabase db) {
        this(new CompteRepository(db), new NatureRepository(db), new PerequationRepository(db),
                new OperationRepository(db));
    }

    public MetierInterface(final CompteRepository compteRepository,
                           final NatureRepository natureRepository,
                           final PerequationRepository perequationRepository,
                           final OperationRepository operationRepository) {
        this.compteRepository = compteRepository;
        this.natureRepository = natureRepository;
        this.perequationRepository = perequationRepository;
        this.operationRepository = operationRepository;
    }

    // --- Comptes (lecture seule sur Android) ---

    public List<Compte> listerComptes() {
        return compteRepository.listerComptes();
    }

    public Optional<Compte> recupererCompte(final long id) {
        return compteRepository.recupererCompte(id);
    }

    public List<TauxInteret> listerTauxPourCompte(final long idCompte) {
        final Optional<Compte> compte = compteRepository.recupererCompte(idCompte);
        return compte.map(value -> value.tauxInterets().values().stream().toList())
                .orElseGet(List::of);
    }

    public TauxInteret creerTaux(final long idCompte, final LocalDate dateTaux,
                                 final java.math.BigDecimal taux) {
        return compteRepository.creerTaux(idCompte, dateTaux, taux);
    }

    public void mettreAJourTaux(final long id, final LocalDate dateTaux,
                                final java.math.BigDecimal taux) {
        compteRepository.mettreAJourTaux(id, dateTaux, taux);
    }

    public void supprimerTaux(final long id) {
        compteRepository.supprimerTaux(id);
    }

    // --- Natures (lecture seule sur Android) ---

    public List<Nature> listerNatures() {
        return natureRepository.listNatures();
    }

    public List<Nature> listerAllNatures() {
        return natureRepository.listAllNatures();
    }

    // --- Péréquations et intérêts (lecture + écriture automatiques) ---

    public void supprimerPerequationOuInteret(final long id) {
        LOG.debug("supprimerPerequationOuInteret {}", id);
        perequationRepository.effacerPerequationOuInteret(id);
    }

    public Optional<Perequation> dernierPerequationAvantDate(final long idCompte,
                                                             final LocalDate dateLimite,
                                                             final Optional<Boolean> automaticOpt) {
        LOG.debug("dernierPerequationAvantDate {} {}", idCompte, dateLimite);
        return perequationRepository.dernierPerequationAvantDate(idCompte, dateLimite,
                automaticOpt);
    }

    public Optional<Perequation> recupererPerequationADate(final long idCompte,
                                                           final LocalDate dateSelectionnee) {
        return perequationRepository.perequationADate(idCompte, dateSelectionnee);
    }

    public Optional<Perequation> interetADate(final long idCompte,
                                              final LocalDate dateSelectionnee) {
        return perequationRepository.interetADate(idCompte, dateSelectionnee);
    }

    public List<Perequation> listerPerequationsPourCompte(final long idCompte,
                                                          final LocalDate debutIntervalle,
                                                          final LocalDate finIntervalle,
                                                          final Optional<Boolean> automaticOpt) {
        return perequationRepository.listerPerequationsPourCompte(idCompte, debutIntervalle,
                finIntervalle, automaticOpt);
    }

    public List<Perequation> listerPerequationsPourNature(final long idNature,
                                                          final LocalDate start,
                                                          final LocalDate end) {
        return perequationRepository.listerPerequationsPourNature(idNature, start, end);
    }

    public List<Perequation> listerPerequationsPourNature(final long idNature) {
        return perequationRepository.listerPerequationsPourNature(idNature);
    }

    public void supprimerInteretsEtPerequationsDuLendemain(final long idCompte,
                                                           final LocalDate dateDebut) {
        LOG.debug("supprimerInteretsEtPerequationsDuLendemain {} {}", idCompte, dateDebut);
        perequationRepository.effacerPerequationsOuInterets(idCompte, dateDebut.plusDays(1));
        perequationRepository.effacerInterets(idCompte, dateDebut);
    }

    public void supprimerPerequationsOuInterets(final long idCompte, final LocalDate dateDebut) {
        LOG.debug("supprimerPerequationsOuInterets {} {}", idCompte, dateDebut);
        perequationRepository.effacerPerequationsOuInterets(idCompte, dateDebut);
    }

    public OperationAffichage mettteAJourOuInsertionPerequation(
            final OperationAffichage operationToEdit, final Perequation updatedOperation) {
        OperationAffichage finalOp = null;
        if (operationToEdit == null || updatedOperation.id() == ID_EMPTY) {
            finalOp = creerPerequationOuInteret(updatedOperation).transformePerequation();
        } else {
            mettreAJourPerequationOuInteret(updatedOperation);
        }
        supprimerPerequationsOuInterets(updatedOperation.idCompte(),
                updatedOperation.date().plusDays(1));
        return finalOp;
    }

    public Perequation creerPerequationOuInteret(final Perequation perequation) {
        LOG.debug("creerPerequationOuInteret {}", perequation);
        final Perequation cree = perequationRepository.ajouterPerequationOuInteret(perequation);
        supprimerPerequationsOuInterets(perequation.idCompte(), perequation.date().plusDays(1));
        return cree;
    }

    public void mettreAJourPerequationOuInteret(final Perequation perequation) {
        LOG.debug("mettreAJourPerequationOuInteret {}", perequation);
        perequationRepository.updatePerequationOuInteret(perequation);
        supprimerPerequationsOuInterets(perequation.idCompte(), perequation.date().plusDays(1));
    }

    // --- Opérations (CRUD complet) ---


    public List<Operation> recupererOperationsPlage(final long idCompte,
                                                    final LocalDate dateDebut,
                                                    final LocalDate dateFinInclusive) {
        return operationRepository.recupererOperationsPlage(idCompte, dateDebut, dateFinInclusive);
    }


    public List<Perequation> listerInteretsPlage(final long idCompte,
                                                 final LocalDate dateDebut,
                                                 final LocalDate dateFinInclusive) {
        return perequationRepository.listerInteretsPlage(idCompte, dateDebut, dateFinInclusive);
    }

    public List<Perequation> listerPerequationsPlage(final long idCompte,
                                                     final LocalDate dateDebut,
                                                     final LocalDate dateFinInclusive) {
        return perequationRepository.listerPerequationsPlage(idCompte, dateDebut, dateFinInclusive);
    }

    public List<Operation> recupererOperationsADate(final long idCompte,
                                                    final LocalDate dateSelectionnee) {
        return operationRepository.recupererOperationsADate(idCompte, dateSelectionnee);
    }

    public List<Operation> listerOperationsPourNature(final long idNature, final LocalDate start,
                                                      final LocalDate end) {
        return operationRepository.listerOperationsPourNature(idNature, start, end);
    }

    public List<Operation> listerOperationsPourNature(final long idNature) {
        return operationRepository.listerOperationsPourNature(idNature);
    }

    public List<Operation> recupereVirement(final UUID virement) {
        return operationRepository.recupereVirement(virement);
    }

    public OperationAffichage mettteAJourOperationOuInsertion(
            final OperationAffichage operationToEdit, final OperationAffichage updatedOperation) {
        OperationAffichage finalOp = null;
        if (operationToEdit == null || updatedOperation.id() == ID_EMPTY) {
            finalOp = creerOperation(updatedOperation.transformeOperation()).transforme(
                    updatedOperation.date());
        } else {
            mettreAJourOperation(updatedOperation.transformeOperation());
        }
        supprimerPerequationsOuInterets(updatedOperation.idCompte(),
                updatedOperation.debut().plusDays(1));
        return finalOp;
    }

    public Operation creerOperation(final Operation operation) {
        LOG.debug("creerOperation {}", operation);
        return operationRepository.creerOperation(operation);
    }

    public void mettreAJourOperation(final Operation operation) {
        LOG.debug("mettreAJourOperation {}", operation);
        operationRepository.updateOperation(operation);
    }

    public void supprimerOperationsRecurrentes(final OperationAffichage operationToDelete) {
        supprimerInteretsEtPerequationsDuLendemain(operationToDelete.idCompte(),
                operationToDelete.debut());
        supprimerOperation(operationToDelete.id());
    }

    public void supprimerOperation(final long id) {
        LOG.debug("supprimerOperation {}", id);
        operationRepository.removeOperation(id);
    }

    public Nature creerNature(final String libelle) {
        return natureRepository.creerNature(libelle);
    }

    public void mettreAJourNature(final long id, final String libelle) {
        natureRepository.mettreAJourNature(id, libelle);
    }

    public void supprimerNatureEtDependances(final long idNature) {
        final Map<Long, LocalDate> datesMinParCompte = new HashMap<>();
        for (final Operation op : operationRepository.listerOperationsPourNature(idNature)) {
            if (op == null || op.debut() == null) {
                continue;
            }
            datesMinParCompte.merge(op.idCompte(), op.debut(),
                    (a, b) -> a.isBefore(b) ? a : b);
        }
        operationRepository.removeOperationsByNature(idNature);
        natureRepository.supprimerNature(idNature);
        for (final Map.Entry<Long, LocalDate> entry : datesMinParCompte.entrySet()) {
            supprimerInteretsEtPerequationsDuLendemain(entry.getKey(),
                    entry.getValue().minusDays(1));
        }
    }

    public void forcerNettoyagePerequationsAutomatiques() {
        for (final Compte compte : listerComptes()) {
            if (compte == null) {
                continue;
            }
            final LocalDate dateRef = compte.dateDebut() != null
                    ? compte.dateDebut().minusDays(1)
                    : LocalDate.MIN;
            supprimerInteretsEtPerequationsDuLendemain(compte.id(), dateRef);
        }
    }

    public Compte creerCompte(final Compte compte) {
        return compteRepository.creerCompte(compte);
    }

    public void mettreAJourCompte(final Compte compte) {
        compteRepository.mettreAJourCompte(compte);
    }

    public void supprimerCompte(final long id) {
        compteRepository.supprimerCompte(id);
    }
}