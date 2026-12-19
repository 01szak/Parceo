package pl.parceo.repository;

import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import org.springframework.data.repository.query.Param;
import pl.parceo.model.dto.GuestCountPerCountry;
import pl.parceo.model.dto.OccupancyPerCamperPlaceType;
import pl.parceo.model.dto.RevenuePerCamperPlace;
import pl.parceo.model.dto.RevenuePerDay;
import pl.parceo.model.entity.Reservation;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface StatisticsRepository extends org.springframework.data.repository.Repository<Reservation, Integer> {

    @Query("""
        SELECT COALESCE(SUM(rt.ammount), 0) rev
        FROM ReservationTransaction rt
        WHERE rt.createdAt BETWEEN :from AND :to
        """)
    double getRevenue(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Query("""
        SELECT new pl.parceo.model.dto.RevenuePerDay(
            CAST(FUNCTION('DATE_FORMAT', rt.createdAt, :pattern) AS String),
            CAST(COALESCE(SUM(rt.ammount), 0) AS double)
        )
        FROM ReservationTransaction rt
        WHERE rt.createdAt BETWEEN :from AND :to
        GROUP BY CAST(FUNCTION('DATE_FORMAT', rt.createdAt, :pattern) AS String)
        """)
    List<RevenuePerDay> getRevenuePerDay(
            @Param("from") LocalDateTime from, @Param("to") LocalDateTime to, @Param("pattern") String pattern);

    /*
     * The three queries below take `to` as the day after the last day of the report, so [from, to) holds the
     * nights of the report. A night belongs to the day it starts on, the same as a stay holds [checkin, checkout),
     * so a reservation contributes only the nights its stay and the report have in common.
     */

    @Query("""
        SELECT COALESCE(SUM(FUNCTION('DATEDIFF', LEAST(r.checkout, :to), GREATEST(r.checkin, :from))), 0) nights
        FROM Reservation r
        WHERE r.checkin < :to AND r.checkout > :from
        """)
    long getNightsSold(@Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("""
        SELECT COALESCE(
            CAST(SUM(FUNCTION('DATEDIFF', LEAST(r.checkout, :to), GREATEST(r.checkin, :from))) AS double)
                / (CAST(FUNCTION('DATEDIFF', :to, :from) AS long) * (SELECT COUNT(cp) FROM CamperPlace cp)),
            0.0
        )
        FROM Reservation r
        WHERE r.checkin < :to AND r.checkout > :from
        """)
    double getOverallOccupancy(@Param("from") LocalDate from, @Param("to") LocalDate to);

    //starts from the places, so a type whose places stood empty for the whole report is listed with 0;
    //the date conditions sit in ON, in WHERE they would turn the LEFT JOIN back into an inner one
    @Query("""
        SELECT new pl.parceo.model.dto.OccupancyPerCamperPlaceType(
            cpt.typeName,
            CAST(COALESCE(SUM(FUNCTION('DATEDIFF', LEAST(r.checkout, :to), GREATEST(r.checkin, :from))), 0) AS double)
                / (CAST(FUNCTION('DATEDIFF', :to, :from) AS long) * COUNT(DISTINCT cp.id))
        )
        FROM CamperPlace cp
        JOIN cp.camperPlaceType cpt
        LEFT JOIN Reservation r ON r.camperPlace = cp AND r.checkin < :to AND r.checkout > :from
        GROUP BY cpt.id, cpt.typeName
        """)
    List<OccupancyPerCamperPlaceType> getOccupancyByCamperPlaceType(@Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("""
        SELECT new pl.parceo.model.dto.GuestCountPerCountry(g.country country, COUNT(DISTINCT g))
        FROM Guest g
        JOIN g.reservations r
        WHERE r.checkout >= :from AND r.checkin <= :to
        GROUP BY g.country
        """)
    List<GuestCountPerCountry> getGuestPerCountryDistribution(@Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("""
        SELECT new pl.parceo.model.dto.RevenuePerCamperPlace(
            r.camperPlace.index,
            CAST(SUM(FUNCTION('DATEDIFF', r.checkout, r.checkin)) AS long),
            CAST(SUM(rt.ammount) AS double)
        )
        FROM ReservationTransaction rt
        JOIN rt.reservation r
        WHERE rt.createdAt BETWEEN :from AND :to
        GROUP BY r.camperPlace.index
        """)
    List<RevenuePerCamperPlace> getRevenuePerCamperPlace(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

}
