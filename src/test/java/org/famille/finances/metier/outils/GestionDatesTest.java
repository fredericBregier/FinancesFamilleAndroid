package org.famille.finances.metier.outils;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.Test;

import java.time.LocalDate;
import java.time.YearMonth;

public class GestionDatesTest {

    @Test
    public void formaterDates_gereNullEtFormatsAttendus() {
        assertThat(GestionDates.formaterDate(null)).isEmpty();
        assertThat(GestionDates.formaterMoisCourt((LocalDate) null)).isEmpty();
        assertThat(GestionDates.formaterMoisAnnee(null)).isEmpty();
        assertThat(GestionDates.formaterMoisCourt((YearMonth) null)).isEmpty();

        final LocalDate d = LocalDate.of(2025, 3, 15);
        assertThat(GestionDates.formaterDate(d)).isEqualTo("15-03-2025");
        assertThat(GestionDates.formaterMoisCourt(d)).isEqualTo("03/25");

        final YearMonth ym = YearMonth.of(2025, 3);
        assertThat(GestionDates.formaterMoisCourt(ym)).isEqualTo("03/25");
        assertThat(GestionDates.formaterMoisAnnee(ym)).contains("2025");
    }
}
