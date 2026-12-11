package com.kisannexus.forecasting;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ForecastActualRepository extends JpaRepository<ForecastActual, Long> {

    List<ForecastActual> findByProductIdAndGeography(Long productId, String geography);

    List<ForecastActual> findByLinkedForecastId(Long linkedForecastId);
}
