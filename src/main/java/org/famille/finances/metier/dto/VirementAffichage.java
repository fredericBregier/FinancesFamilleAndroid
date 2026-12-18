package org.famille.finances.metier.dto;

import org.famille.finances.metier.dto.OperationAffichage;

public record VirementAffichage(OperationAffichage operationAffichage, long id_compte_cible) {
}
