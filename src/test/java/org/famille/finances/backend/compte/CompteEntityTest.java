package org.famille.finances.backend.compte;

import org.famille.finances.metier.dto.Compte;
import org.famille.finances.metier.dto.TauxInteret;
import org.famille.finances.metier.dto.TypeCompte;
import org.junit.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.TreeMap;

import static org.assertj.core.api.Assertions.assertThat;

public class CompteEntityTest {

    @Test
    public void gettersSettersEtToDto_fonctionnentEtArrondissentBalance() {
        final LocalDate debut = LocalDate.of(2025, 1, 1);
        final TreeMap<LocalDate, TauxInteret> taux = new TreeMap<>();
        final CompteEntity entity = new CompteEntity()
                .setId(42L)
                .setNom("Courant")
                .setBalanceInitial(new BigDecimal("123.456"))
                .setDateDebut(debut)
                .setType(TypeCompte.COURANT);

        assertThat(entity.getId()).isEqualTo(42L);
        assertThat(entity.getNom()).isEqualTo("Courant");
        assertThat(entity.getBalanceInitial()).isEqualByComparingTo("123.46");
        assertThat(entity.getDateDebut()).isEqualTo(debut);
        assertThat(entity.getType()).isEqualTo(TypeCompte.COURANT);

        final Compte dto = entity.toDto(taux);
        assertThat(dto.id()).isEqualTo(42L);
        assertThat(dto.nom()).isEqualTo("Courant");
        assertThat(dto.balanceInitial()).isEqualByComparingTo("123.46");
        assertThat(dto.dateDebut()).isEqualTo(debut);
        assertThat(dto.type()).isEqualTo(TypeCompte.COURANT);
        assertThat(dto.tauxInterets()).isSameAs(taux);
    }

    @Test
    public void setBalanceInitialNull_metAZero() {
        final CompteEntity entity = new CompteEntity().setBalanceInitial(null);
        assertThat(entity.getBalanceInitial()).isEqualByComparingTo("0");
        assertThat(entity.toDto(new TreeMap<>()).balanceInitial()).isEqualByComparingTo("0");
    }
}
