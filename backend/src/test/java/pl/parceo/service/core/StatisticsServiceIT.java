package pl.parceo.service.core;

import org.junit.jupiter.api.Test;
import pl.parceo.BaseIT;
import pl.parceo.model.constant.Country;
import pl.parceo.model.constant.RevenueGranularity;
import pl.parceo.model.dto.GuestCountPerCountry;
import pl.parceo.model.dto.RevenuePerDay;
import pl.parceo.model.entity.CamperPlaceType;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

public class StatisticsServiceIT extends BaseIT {

    @Test
    public void shouldReturnRevenueOnlyFromPaidReservations() {
        // Given
        final var paidReservation = createReservationWithNewData(
                "SVC_REV_PAID_TYPE", BigDecimal.valueOf(42), "1_SVC_REV_PAID_CP",
                "Jan", "Kowalski", Country.PERU,
                LocalDate.parse("2100-01-01"), LocalDate.parse("2100-01-02"), true
        );
        createReservationWithNewData(
                "SVC_REV_UNPAID_TYPE", BigDecimal.valueOf(999), "2_SVC_REV_UNPAID_CP",
                "Adam", "Nowak", Country.PERU,
                LocalDate.parse("2100-01-01"), LocalDate.parse("2100-01-02"), false
        );

        // When - also exercises the LocalDate -> java.util.Date conversion in StatisticsService.getRevenue
        final var revenue = statisticsService.getRevenue(LocalDate.now().minusDays(1), LocalDate.now().plusDays(1));

        // Then - only the paid reservation's transaction should count
        assertThat(revenue).isEqualTo(paidReservation.getPrice().doubleValue());
    }

    @Test
    public void shouldReturnCorrectGuestPerCountryDistribution() {
        // Given (2 new guests, different countries, each with one reservation)
        createReservationWithNewData("TYPE1",
                BigDecimal.valueOf(123), "1", "GUEST_FN1", "GUEST_LN1", Country.POLAND,
                LocalDate.parse("2030-01-01"), LocalDate.parse("2030-01-05"), false
        );
        createReservationWithNewData(
                "TYPE2",
                BigDecimal.valueOf(123), "2", "GUEST_FN2", "GUEST_LN2", Country.GERMANY,
                LocalDate.parse("2030-01-01"), LocalDate.parse("2030-01-05"), false
        );

        // When
        final var distribution = statisticsService.getGuestPerCountryDistribution(
                LocalDate.parse("2030-01-01"), LocalDate.parse("2030-01-31")
        );

        // Then
        assertThat(distribution).hasSize(2);
        assertThat(distribution).allSatisfy(d -> assertThat(d.guestCount()).isEqualTo(1L));
    }

    @Test
    public void shouldSumOnlyAmountsFromTransactionsCreatedWithinRange() {
        // Given - one paid reservation (creates a ReservationTransaction) and one unpaid (no transaction)
        final var paidReservation = createReservationWithNewData(
                "REV_PAID_TYPE", BigDecimal.valueOf(42), "1_REV_PAID_CP",
                "Jan", "Kowalski", Country.POLAND,
                LocalDate.parse("2031-01-01"), LocalDate.parse("2031-01-02"), true
        );
        createReservationWithNewData(
                "REV_UNPAID_TYPE", BigDecimal.valueOf(999), "2_REV_UNPAID_CP",
                "Adam", "Nowak", Country.POLAND,
                LocalDate.parse("2031-01-01"), LocalDate.parse("2031-01-02"), false
        );

        final var from = LocalDate.now().minusDays(1);
        final var to = LocalDate.now().plusDays(1);

        // When
        final var revenue = statisticsService.getRevenue(from, to);

        // Then - only the paid reservation's transaction should count, never the reservation's nominal price directly
        assertThat(revenue).isEqualTo(paidReservation.getPrice().doubleValue());
    }

    @Test
    public void shouldSumNightsAcrossReservationsCheckingInWithinRange() {
        // Given - 2 nights + 3 nights inside the range, 4 nights outside of it
        createReservationWithNewData("NIGHTS_TYPE1", BigDecimal.valueOf(10), "1_NIGHTS_CP", "Jan", "Kowalski", Country.POLAND,
                LocalDate.parse("2031-02-01"), LocalDate.parse("2031-02-03"), false);
        createReservationWithNewData("NIGHTS_TYPE2", BigDecimal.valueOf(10), "2_NIGHTS_CP", "Adam", "Nowak", Country.POLAND,
                LocalDate.parse("2031-02-05"), LocalDate.parse("2031-02-08"), false);
        createReservationWithNewData("NIGHTS_TYPE3", BigDecimal.valueOf(10), "3_NIGHTS_CP", "Eva", "Zielinska", Country.POLAND,
                LocalDate.parse("2032-01-01"), LocalDate.parse("2032-01-05"), false);

        // When
        final var nights = statisticsService.getNightsSold(LocalDate.parse("2031-02-01"), LocalDate.parse("2031-02-28"));

        // Then
        assertThat(nights).isEqualTo(5L);
    }

    @Test
    public void shouldSumNightsAcrossReservationsCheckingInWithinRangeWithPartialReservation() {
        // Given - 2 nights + 3 nights inside the range, 4 nights outside of it
        createReservationWithNewData("NIGHTS_TYPE2", BigDecimal.valueOf(10), "1_NIGHTS_CP", "Jan", "Kowalski", Country.POLAND,
                LocalDate.parse("2031-01-01"), LocalDate.parse("2031-01-10"), false);

        // When
        final var nights = statisticsService.getNightsSold(LocalDate.parse("2031-01-01"), LocalDate.parse("2031-01-06"));

        assertThat(nights).isEqualTo(6L);
    }

    @Test
    public void shouldComputeOverallOccupancyAcrossAllCamperPlaces() {
        // Given - 1 camper place, occupied for 2 nights out of a 5-day window -> occupancy 0.4
        createReservationWithNewData("OCC_TYPE", BigDecimal.valueOf(10), "1_OCC_CP", "Jan", "Kowalski", Country.POLAND,
                LocalDate.parse("2031-03-01"), LocalDate.parse("2031-03-03"), false);

        // When
        final var occupancy = statisticsService.getOverallOccupancy(LocalDate.parse("2031-03-01"), LocalDate.parse("2031-03-05"));

        // Then
        assertThat(occupancy).isEqualTo(0.4);
    }

    @Test
    public void shouldComputeOccupancyPerCamperPlaceType() {
        // Given
        createReservationWithNewData("OCCT_TYPE", BigDecimal.valueOf(10), "1_OCCT_CP", "Jan", "Kowalski", Country.POLAND,
                LocalDate.parse("2031-04-01"), LocalDate.parse("2031-04-03"), false);

        // When
        final var result = statisticsService.getOccupancyByCamperPlaceType(LocalDate.parse("2031-04-01"), LocalDate.parse("2031-04-05"));

        // Then
        assertThat(result).hasSize(1);
        assertThat(result.get(0).typeName()).isEqualTo("OCCT_TYPE");
        assertThat(result.get(0).occupancy()).isEqualTo(0.4);
    }

    @Test
    public void shouldCountDistinctGuestsPerCountryWithinRange() {
        // Given - one guest per country, both checking in within range
        createReservationWithNewData("GUEST_DIST_TYPE1", BigDecimal.valueOf(10), "1_GUEST_DIST_CP", "Jan", "Kowalski", Country.POLAND,
                LocalDate.parse("2031-05-01"), LocalDate.parse("2031-05-03"), false);
        createReservationWithNewData("GUEST_DIST_TYPE2", BigDecimal.valueOf(10), "2_GUEST_DIST_CP", "Hans", "Muller", Country.GERMANY,
                LocalDate.parse("2031-05-01"), LocalDate.parse("2031-05-03"), false);

        // When
        final var result = statisticsService.getGuestPerCountryDistribution(LocalDate.parse("2031-05-01"), LocalDate.parse("2031-05-10"));

        // Then
        assertThat(result).hasSize(2);
        assertThat(result).extracting(GuestCountPerCountry::country)
                .containsExactlyInAnyOrder(Country.POLAND.getIsoCode(), Country.GERMANY.getIsoCode());
        assertThat(result).allSatisfy(r -> assertThat(r.guestCount()).isEqualTo(1L));
    }

    @Test
    public void shouldGroupRevenueIntoASingleBucketPerGranularity() {
        // Given - two paid reservations, so two transactions, both recorded today
        createReservationWithNewData("DAY_TYPE1", BigDecimal.valueOf(30), "1_DAY_CP", "Jan", "Kowalski", Country.POLAND,
                LocalDate.parse("2031-07-01"), LocalDate.parse("2031-07-02"), true);
        createReservationWithNewData("DAY_TYPE2", BigDecimal.valueOf(12), "2_DAY_CP", "Adam", "Nowak", Country.POLAND,
                LocalDate.parse("2031-08-01"), LocalDate.parse("2031-08-02"), true);

        final var today = LocalDate.now();
        final var from = today.minusDays(1);
        final var to = today.plusDays(1);

        // When
        final var perDay = statisticsService.getRevenuePerDay(from, to, RevenueGranularity.DAY);
        final var perMonth = statisticsService.getRevenuePerDay(from, to, RevenueGranularity.MONTH);

        // Then
        assertThat(perDay).hasSize(1);
        assertThat(perDay.getFirst().day()).isEqualTo(today.toString());
        assertThat(perDay.getFirst().revenue()).isEqualTo(42.0);

        assertThat(perMonth).hasSize(1);
        assertThat(perMonth.getFirst().day()).isEqualTo(today.withDayOfMonth(1).toString());
        assertThat(perMonth.getFirst().revenue()).isEqualTo(42.0);
    }

    @Test
    public void shouldSumRevenuePerDayToTheSameTotalAsGetRevenue() {
        // Given
        createReservationWithNewData("SUM_TYPE1", BigDecimal.valueOf(30), "1_SUM_CP", "Jan", "Kowalski", Country.POLAND,
                LocalDate.parse("2031-09-01"), LocalDate.parse("2031-09-02"), true);
        createReservationWithNewData("SUM_TYPE2", BigDecimal.valueOf(12), "2_SUM_CP", "Adam", "Nowak", Country.POLAND,
                LocalDate.parse("2031-09-05"), LocalDate.parse("2031-09-06"), true);

        final var from = LocalDate.now().minusDays(1);
        final var to = LocalDate.now().plusDays(1);

        // When
        final var total = statisticsService.getRevenue(from, to);
        final var buckets = statisticsService.getRevenuePerDay(from, to, RevenueGranularity.DAY);

        // Then - the two queries only differ by GROUP BY, so the chart has to add up to the tile
        assertThat(buckets.stream().mapToDouble(RevenuePerDay::revenue).sum()).isEqualTo(total);
    }

    @Test
    public void shouldReturnZeroedStatisticsForAPeriodWithoutAnyData() {
        // Given - nothing was created, so every SUM over the period is NULL
        final var from = LocalDate.parse("2033-01-01");
        final var to = LocalDate.parse("2033-01-31");

        // When & Then
        assertThat(statisticsService.getRevenue(from, to)).isEqualTo(0.0);
        assertThat(statisticsService.getRevenuePerDay(
                from, to, RevenueGranularity.DAY)).isEmpty();
        assertThat(statisticsService.getNightsSold(from, to)).isEqualTo(0L);
        assertThat(statisticsService.getOverallOccupancy(from, to)).isEqualTo(0.0);
        assertThat(statisticsService.getOccupancyByCamperPlaceType(from, to)).isEmpty();
        assertThat(statisticsService.getGuestPerCountryDistribution(from, to)).isEmpty();
        assertThat(statisticsService.getRevenuePerCamperPlace(from, to)).isEmpty();
    }

    @Test
    public void shouldComputeRevenueAndNightsSoldPerCamperPlace() {
        // Given - a single paid reservation, 2 nights
        final var paidReservation = createReservationWithNewData("REV_CP_TYPE", BigDecimal.valueOf(20), "1_REV_CP_INDEX", "Jan", "Kowalski", Country.POLAND,
                LocalDate.parse("2031-06-01"), LocalDate.parse("2031-06-03"), true);

        // When
        final var result = statisticsService.getRevenuePerCamperPlace(LocalDate.now(), LocalDate.now().plusDays(1));

        // Then
        assertThat(result).hasSize(1);
        assertThat(result.get(0).camperPlaceIndex()).isEqualTo("1_REV_CP_INDEX");
        assertThat(result.get(0).nightsSold()).isEqualTo(2L);
        assertThat(result.get(0).revenue()).isEqualTo(paidReservation.getPrice().doubleValue());
    }

    @Test
    public void overallOccupancyShouldIncludeOnlyTheOccupiedDaysOfTheGivenPeriod() {
        //given
        var cpt = camperPlaceTypeService.create(new CamperPlaceType("type", BigDecimal.valueOf(100)));
        var cp1 = createCamperPlace("1", cpt);
        var cp2 = createCamperPlace("2", cpt);
        var g = createGuest("fName", "lName", Country.AFGHANISTAN);
        var nowPlusTen = LocalDate.now().plusDays(10);
        createReservation(cp1, nowPlusTen, nowPlusTen.plusDays(1), g, true);
        createReservation(cp2, nowPlusTen.minusDays(2), nowPlusTen.plusDays(2), g, true);

        //when
        var actual = statisticsService.getOverallOccupancy(nowPlusTen, nowPlusTen);

        //then
        assertThat(actual).isEqualTo(1D);
    }

    @Test
    public void nightsSoldShouldNotLoseTheNightBetweenTwoMonths() {
        // Given - 3 nights: 30-31.01, 31.01-01.02, 01-02.02
        createReservationWithNewData("MONTHS_TYPE", BigDecimal.valueOf(10), "1_MONTHS_CP", "Jan", "Kowalski", Country.POLAND,
                LocalDate.parse("2031-01-30"), LocalDate.parse("2031-02-02"), false);

        // When
        final var january = statisticsService.getNightsSold(LocalDate.parse("2031-01-01"), LocalDate.parse("2031-01-31"));
        final var february = statisticsService.getNightsSold(LocalDate.parse("2031-02-01"), LocalDate.parse("2031-02-28"));

        // Then
        assertThat(january).isEqualTo(2L);
        assertThat(february).isEqualTo(1L);
    }

    @Test
    public void nightsSoldShouldCountTheNightOfASingleDayReport() {
        // Given
        createReservationWithNewData("ONE_DAY_TYPE", BigDecimal.valueOf(10), "1_ONE_DAY_CP", "Jan", "Kowalski", Country.POLAND,
                LocalDate.parse("2031-01-01"), LocalDate.parse("2031-01-10"), false);

        // When
        final var nights = statisticsService.getNightsSold(LocalDate.parse("2031-01-05"), LocalDate.parse("2031-01-05"));

        // Then
        assertThat(nights).isEqualTo(1L);
    }

    @Test
    public void overallOccupancyShouldCountOnlyTheNightsOverlappingThePeriod() {
        // Given - one place, a stay 25.01-02.02: only its night 01-02.02 falls into the 10-day report 01-10.02
        createReservationWithNewData("OVERLAP_TYPE", BigDecimal.valueOf(10), "1_OVERLAP_CP", "Jan", "Kowalski", Country.POLAND,
                LocalDate.parse("2031-01-25"), LocalDate.parse("2031-02-02"), false);

        // When
        final var occupancy = statisticsService.getOverallOccupancy(LocalDate.parse("2031-02-01"), LocalDate.parse("2031-02-10"));

        // Then
        assertThat(occupancy).isEqualTo(0.1);
    }

    @Test
    public void overallOccupancyShouldBeFullWhenAStayCoversTheWholePeriod() {
        // Given - one place, booked for the whole of March and longer
        createReservationWithNewData("COVER_TYPE", BigDecimal.valueOf(10), "1_COVER_CP", "Jan", "Kowalski", Country.POLAND,
                LocalDate.parse("2031-02-25"), LocalDate.parse("2031-04-05"), false);

        // When
        final var occupancy = statisticsService.getOverallOccupancy(LocalDate.parse("2031-03-01"), LocalDate.parse("2031-03-31"));

        // Then
        assertThat(occupancy).isEqualTo(1.0);
    }

    @Test
    public void overallOccupancyShouldBeFullForAMonthBookedNightByNight() {
        // Given - one place, every night of March: 01-02.03 .. 31.03-01.04
        createReservationWithNewData("MONTH_FULL_TYPE", BigDecimal.valueOf(10), "1_MONTH_FULL_CP", "Jan", "Kowalski", Country.POLAND,
                LocalDate.parse("2031-03-01"), LocalDate.parse("2031-04-01"), false);

        // When
        final var occupancy = statisticsService.getOverallOccupancy(LocalDate.parse("2031-03-01"), LocalDate.parse("2031-03-31"));

        // Then
        assertThat(occupancy).isEqualTo(1.0);
    }

    @Test
    public void occupancyPerTypeShouldNotExceedTheNightsOfThePeriod() {
        // Given - one place occupied 01-11.04, the report is a single day inside the stay
        createReservationWithNewData("CLIP_TYPE", BigDecimal.valueOf(10), "1_CLIP_CP", "Jan", "Kowalski", Country.POLAND,
                LocalDate.parse("2031-04-01"), LocalDate.parse("2031-04-11"), false);

        // When
        final var result = statisticsService.getOccupancyByCamperPlaceType(LocalDate.parse("2031-04-05"), LocalDate.parse("2031-04-05"));

        // Then
        assertThat(result).hasSize(1);
        assertThat(result.get(0).occupancy()).isEqualTo(1.0);
    }

    @Test
    public void occupancyPerTypeShouldCountOnlyTheNightsOverlappingThePeriod() {
        // Given - one place, a stay 25.01-02.02: 1 of its 8 nights falls into the 10-day report 01-10.02
        createReservationWithNewData("TYPE_OVERLAP_TYPE", BigDecimal.valueOf(10), "1_TYPE_OVERLAP_CP", "Jan", "Kowalski", Country.POLAND,
                LocalDate.parse("2031-01-25"), LocalDate.parse("2031-02-02"), false);

        // When
        final var result = statisticsService.getOccupancyByCamperPlaceType(LocalDate.parse("2031-02-01"), LocalDate.parse("2031-02-10"));

        // Then
        assertThat(result).hasSize(1);
        assertThat(result.get(0).occupancy()).isEqualTo(0.1);
    }

    @Test
    public void occupancyPerTypeShouldListTypesWithPlacesButNoStays() {
        // Given - a type with a place, never booked
        var cpt = camperPlaceTypeService.create(new CamperPlaceType("EMPTY_TYPE", BigDecimal.valueOf(100)));
        createCamperPlace("1_EMPTY_CP", cpt);

        // When
        final var result = statisticsService.getOccupancyByCamperPlaceType(LocalDate.parse("2031-04-01"), LocalDate.parse("2031-04-30"));

        // Then
        assertThat(result).hasSize(1);
        assertThat(result.get(0).typeName()).isEqualTo("EMPTY_TYPE");
        assertThat(result.get(0).occupancy()).isEqualTo(0.0);
    }

}
