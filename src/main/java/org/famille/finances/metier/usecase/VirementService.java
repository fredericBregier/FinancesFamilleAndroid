package org.famille.finances.metier.usecase;

import static org.famille.finances.configuration.ConfigurationFinancesService.ID_EMPTY;

import org.famille.finances.metier.TransactionRunner;
import org.famille.finances.metier.dto.Operation;
import org.famille.finances.metier.dto.OperationAffichage;
import org.famille.finances.metier.dto.TypeTransaction;
import org.famille.finances.metier.dto.VirementAffichage;
import org.famille.finances.metier.proxy.MetierInterface;

import java.util.List;

public class VirementService {
    private final MetierInterface metierInterface;
    private final CalculDeltaAjustement calculDeltaAjustement;
    private final TransactionRunner transactionRunner;

    public VirementService(final CalculDeltaAjustement calculDeltaAjustement,
                           final MetierInterface metierInterface,
                           final TransactionRunner transactionRunner) {
        this.metierInterface = metierInterface;
        this.calculDeltaAjustement = calculDeltaAjustement;
        this.transactionRunner = transactionRunner;
    }

    public VirementAffichage recupererVirement(final OperationAffichage operationAffichage) {
        final List<Operation> operationsOriginaux =
                metierInterface.recupereVirement(operationAffichage.virement());
        if (operationsOriginaux.size() != 2) {
            throw new IllegalArgumentException("Le virement n'a pas été retrouvé");
        }
        final Operation first = premier(operationsOriginaux);
        final Operation second = dernier(operationsOriginaux);
        assert first != null;
        assert second != null;
        if (first.typeTransaction().equals(TypeTransaction.DEPENSE)) {
            return new VirementAffichage(first.transforme(first.debut()), second.idCompte());
        } else {
            return new VirementAffichage(second.transforme(first.debut()), first.idCompte());
        }
    }

    public Operation creerVirement(final OperationAffichage creation, final long idCompteCible) {
        if (creation.idCompte() == idCompteCible) {
            throw new IllegalArgumentException(
                    "Le compte source ne peut pas être le même que le " + "compte cible");
        }
        return transactionRunner.inTransaction(() -> {
            final Operation source = creation.transformeOperation();
            final Operation destination =
                    new Operation(ID_EMPTY, idCompteCible, source.idNature(), source.label(),
                            source.montant(),
                            source.typeTransaction().equals(TypeTransaction.DEPENSE) ?
                                    TypeTransaction.RECETTE : TypeTransaction.DEPENSE,
                            source.typeFrequence(), source.frequence(), source.debut(),
                            source.fin(), source.virement());
            final Operation sourceFinale = metierInterface.creerOperation(source);
            final Operation destinationFinale = metierInterface.creerOperation(destination);
            metierInterface.supprimerPerequationsOuInterets(sourceFinale.idCompte(),
                    sourceFinale.debut().plusDays(1));
            metierInterface.supprimerPerequationsOuInterets(destinationFinale.idCompte(),
                    destinationFinale.debut().plusDays(1));
            calculDeltaAjustement.invalideDeltaCompte(sourceFinale.idCompte(),
                    sourceFinale.debut());
            calculDeltaAjustement.invalideDeltaCompte(destinationFinale.idCompte(),
                    destinationFinale.debut());
            return sourceFinale;
        });
    }

    public Operation modifierVirement(final OperationAffichage modifie, final long idCompteCible) {
        if (modifie.idCompte() == idCompteCible) {
            throw new IllegalArgumentException(
                    "Le compte source ne peut pas être le même que le " + "compte cible");
        }
        return transactionRunner.inTransaction(() -> {
            final List<Operation> operationsOriginaux =
                    metierInterface.recupereVirement(modifie.virement());
            if (operationsOriginaux.size() != 2) {
                throw new IllegalArgumentException("Le virement n'a pas été retrouvé");
            }
            final Operation first = premier(operationsOriginaux);
            final Operation second = dernier(operationsOriginaux);
            assert first != null;
            assert second != null;
            final long idAncien = first.id() == modifie.id() ? second.id() : first.id();
            final Operation source = modifie.transformeOperation();
            final Operation destination =
                    new Operation(idAncien, idCompteCible, source.idNature(), source.label(),
                            source.montant(),
                            source.typeTransaction().equals(TypeTransaction.DEPENSE) ?
                                    TypeTransaction.RECETTE : TypeTransaction.DEPENSE,
                            source.typeFrequence(), source.frequence(), source.debut(),
                            source.fin(), source.virement());
            metierInterface.mettreAJourOperation(source);
            metierInterface.mettreAJourOperation(destination);
            metierInterface.supprimerPerequationsOuInterets(source.idCompte(),
                    source.debut().plusDays(1));
            metierInterface.supprimerPerequationsOuInterets(destination.idCompte(),
                    destination.debut().plusDays(1));
            metierInterface.supprimerPerequationsOuInterets(first.idCompte(),
                    first.debut().plusDays(1));
            metierInterface.supprimerPerequationsOuInterets(second.idCompte(),
                    second.debut().plusDays(1));
            calculDeltaAjustement.invalideDeltaCompte(source.idCompte(), source.debut());
            calculDeltaAjustement.invalideDeltaCompte(destination.idCompte(), destination.debut());
            calculDeltaAjustement.invalideDeltaCompte(first.idCompte(), first.debut());
            calculDeltaAjustement.invalideDeltaCompte(second.idCompte(), second.debut());
            return source;
        });
    }

    public void supprimerVirement(final OperationAffichage supprimer) {
        transactionRunner.runInTransaction(() -> {
            final List<Operation> operationsOriginaux =
                    metierInterface.recupereVirement(supprimer.virement());
            if (operationsOriginaux.size() != 2) {
                throw new IllegalArgumentException("Le virement n'a pas été retrouvé");
            }
            final Operation first = premier(operationsOriginaux);
            final Operation second = dernier(operationsOriginaux);
            assert first != null;
            assert second != null;
            metierInterface.supprimerOperation(first.id());
            metierInterface.supprimerOperation(second.id());
            metierInterface.supprimerPerequationsOuInterets(first.idCompte(),
                    first.debut().plusDays(1));
            metierInterface.supprimerPerequationsOuInterets(second.idCompte(),
                    second.debut().plusDays(1));
            calculDeltaAjustement.invalideDeltaCompte(first.idCompte(), first.debut());
            calculDeltaAjustement.invalideDeltaCompte(second.idCompte(), second.debut());
        });
    }

    public void supprimerVirementIsole(final OperationAffichage supprimer) {
        transactionRunner.runInTransaction(() -> {
            final List<Operation> operationsOriginaux =
                    metierInterface.recupereVirement(supprimer.virement());
            if (operationsOriginaux.isEmpty()) {
                if (supprimer.id() != 0L) {
                    metierInterface.supprimerOperation(supprimer.id());
                }
            } else {
                for (final Operation op : operationsOriginaux) {
                    metierInterface.supprimerOperation(op.id());
                    metierInterface.supprimerPerequationsOuInterets(op.idCompte(),
                            op.debut().plusDays(1));
                    calculDeltaAjustement.invalideDeltaCompte(op.idCompte(), op.debut());
                }
            }
            metierInterface.supprimerPerequationsOuInterets(supprimer.idCompte(),
                    supprimer.debut().plusDays(1));
            calculDeltaAjustement.invalideDeltaCompte(supprimer.idCompte(), supprimer.debut());
        });
    }

    private Operation premier(final List<Operation> operations) {
        return operations.isEmpty() ? null : operations.get(0);
    }

    private Operation dernier(final List<Operation> operations) {
        return operations.isEmpty() ? null : operations.get(operations.size() - 1);

    }
}
