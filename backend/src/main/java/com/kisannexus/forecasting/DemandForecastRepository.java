package com.kisannexus.forecasting;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.List;

public interface DemandForecastRepository
        extends JpaRepository<DemandForecast, Long> {

    List<DemandForecast> findByProductId(Long productId);

    List<DemandForecast> findByProductIdAndGeographyAndForecastDate(
            Long productId,
            String geography,
            LocalDate forecastDate
    );

    @Query("SELECT df FROM DemandForecast df JOIN FETCH df.product ORDER BY df.forecastDate ASC")
    List<DemandForecast> findAllWithProductOrderByForecastDateAsc();
}
