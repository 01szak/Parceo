package pl.parceo.service.core;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import pl.parceo.model.constant.RevenueGranularity;
import pl.parceo.model.dto.GuestCountPerCountry;
import pl.parceo.model.dto.OccupancyPerCamperPlaceType;
import pl.parceo.model.dto.RevenuePerCamperPlace;
import pl.parceo.model.dto.RevenuePerDay;
import pl.parceo.repository.StatisticsRepository;

import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
public class StatisticsService {

    private final StatisticsRepository statisticsRepository;

    public double getRevenue(LocalDate from, LocalDate to) {
        return statisticsRepository.getRevenue(from.atStartOfDay(), to.plusDays(1).atStartOfDay());
    }

    public List<RevenuePerDay> getRevenuePerDay(LocalDate from, LocalDate to, RevenueGranularity granularity) {
        return statisticsRepository.getRevenuePerDay(from.atStartOfDay(), to.plusDays(1).atStartOfDay(), granularity.getPattern());
    }

    public long getNightsSold(LocalDate from, LocalDate to) {
        return statisticsRepository.getNightsSold(from, to.plusDays(1));
    }

    public double getOverallOccupancy(LocalDate from, LocalDate to) {
        return statisticsRepository.getOverallOccupancy(from, to.plusDays(1));
    }

    public List<OccupancyPerCamperPlaceType> getOccupancyByCamperPlaceType(LocalDate from, LocalDate to) {
        return statisticsRepository.getOccupancyByCamperPlaceType(from, to.plusDays(1));
    }

    public List<GuestCountPerCountry> getGuestPerCountryDistribution(LocalDate from, LocalDate to) {
        return statisticsRepository.getGuestPerCountryDistribution(from, to);
    }

    public List<RevenuePerCamperPlace> getRevenuePerCamperPlace(LocalDate from, LocalDate to) {
        return statisticsRepository.getRevenuePerCamperPlace(from.atStartOfDay(), to.plusDays(1).atStartOfDay());
    }
}
