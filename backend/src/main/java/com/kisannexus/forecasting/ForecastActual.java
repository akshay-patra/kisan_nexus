package com.kisannexus.forecasting;

import com.kisannexus.common.enums.QuantityUnit;
import com.kisannexus.products.Product;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/**
 * Actual observed demand stored separately from DemandForecast for accuracy evaluation.
 */
@Entity
@Table(
    name = "forecast_actuals",
    indexes = {
        @Index(name = "idx_forecast_actuals_product_geo_date", columnList = "product_id, geography, actual_date"),
        @Index(name = "idx_forecast_actuals_linked_forecast", columnList = "linked_forecast_id")
    }
)
public class ForecastActual {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Column(nullable = false, length = 150)
    private String geography = "ALL";

    @Column(name = "actual_date", nullable = false)
    private LocalDate actualDate;

    @Column(name = "actual_quantity", nullable = false, precision = 14, scale = 3)
    private BigDecimal actualQuantity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private QuantityUnit unit;

    @Column(nullable = false, length = 100)
    private String source;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "linked_forecast_id")
    private DemandForecast linkedForecast;

    @Column(name = "recorded_at", nullable = false, updatable = false)
    private Instant recordedAt;

    public ForecastActual() {
    }

    @PrePersist
    protected void onCreate() {
        if (recordedAt == null) {
            recordedAt = Instant.now();
        }
        if (geography == null) {
            geography = "ALL";
        }
    }

    public Long getId() {
        return id;
    }

    public Product getProduct() {
        return product;
    }

    public void setProduct(Product product) {
        this.product = product;
    }

    public String getGeography() {
        return geography;
    }

    public void setGeography(String geography) {
        this.geography = geography;
    }

    public LocalDate getActualDate() {
        return actualDate;
    }

    public void setActualDate(LocalDate actualDate) {
        this.actualDate = actualDate;
    }

    public BigDecimal getActualQuantity() {
        return actualQuantity;
    }

    public void setActualQuantity(BigDecimal actualQuantity) {
        this.actualQuantity = actualQuantity;
    }

    public QuantityUnit getUnit() {
        return unit;
    }

    public void setUnit(QuantityUnit unit) {
        this.unit = unit;
    }

    public String getSource() {
        return source;
    }

    public void setSource(String source) {
        this.source = source;
    }

    public DemandForecast getLinkedForecast() {
        return linkedForecast;
    }

    public void setLinkedForecast(DemandForecast linkedForecast) {
        this.linkedForecast = linkedForecast;
    }

    public Instant getRecordedAt() {
        return recordedAt;
    }
}
