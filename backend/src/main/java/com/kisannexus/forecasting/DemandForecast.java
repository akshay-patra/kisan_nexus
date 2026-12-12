package com.kisannexus.forecasting;

import com.kisannexus.common.enums.QuantityUnit;
import com.kisannexus.products.Product;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(
    name = "demand_forecasts",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_forecast_product_geo_date_horizon_model",
            columnNames = {"product_id", "geography", "forecast_date", "horizon_days", "model_version"}
        )
    },
    indexes = {
        @Index(name = "idx_demand_forecasts_product_date", columnList = "product_id, forecast_date")
    }
)
public class DemandForecast {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Column(nullable = false, length = 150)
    private String geography = "ALL";

    @Column(name = "forecast_date", nullable = false)
    private LocalDate forecastDate;

    @Column(name = "horizon_days", nullable = false)
    private Integer horizonDays = 7;

    @Column(name = "predicted_quantity", nullable = false, precision = 14, scale = 3)
    private BigDecimal predictedQuantity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private QuantityUnit unit;

    @Column(precision = 5, scale = 4)
    private BigDecimal confidence;

    @Column(name = "lower_range", precision = 14, scale = 3)
    private BigDecimal lowerRange;

    @Column(name = "upper_range", precision = 14, scale = 3)
    private BigDecimal upperRange;

    @Column(name = "model_name", nullable = false, length = 100)
    private String modelName = "baseline";

    @Column(name = "model_version", nullable = false, length = 50)
    private String modelVersion = "v1";

    @Column(name = "input_window", length = 100)
    private String inputWindow;

    @Column(name = "generated_at", nullable = false)
    private Instant generatedAt;

    public DemandForecast() {
    }

    @PrePersist
    protected void onCreate() {
        if (generatedAt == null) {
            generatedAt = Instant.now();
        }
        if (geography == null) {
            geography = "ALL";
        }
        if (horizonDays == null) {
            horizonDays = 7;
        }
        if (modelName == null) {
            modelName = "baseline";
        }
        if (modelVersion == null) {
            modelVersion = "v1";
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

    public LocalDate getForecastDate() {
        return forecastDate;
    }

    public void setForecastDate(LocalDate forecastDate) {
        this.forecastDate = forecastDate;
    }

    public Integer getHorizonDays() {
        return horizonDays;
    }

    public void setHorizonDays(Integer horizonDays) {
        this.horizonDays = horizonDays;
    }

    public BigDecimal getPredictedQuantity() {
        return predictedQuantity;
    }

    public void setPredictedQuantity(BigDecimal predictedQuantity) {
        this.predictedQuantity = predictedQuantity;
    }

    public QuantityUnit getUnit() {
        return unit;
    }

    public void setUnit(QuantityUnit unit) {
        this.unit = unit;
    }

    public BigDecimal getConfidence() {
        return confidence;
    }

    public void setConfidence(BigDecimal confidence) {
        this.confidence = confidence;
    }

    public BigDecimal getLowerRange() {
        return lowerRange;
    }

    public void setLowerRange(BigDecimal lowerRange) {
        this.lowerRange = lowerRange;
    }

    public BigDecimal getUpperRange() {
        return upperRange;
    }

    public void setUpperRange(BigDecimal upperRange) {
        this.upperRange = upperRange;
    }

    public String getModelName() {
        return modelName;
    }

    public void setModelName(String modelName) {
        this.modelName = modelName;
    }

    public String getModelVersion() {
        return modelVersion;
    }

    public void setModelVersion(String modelVersion) {
        this.modelVersion = modelVersion;
    }

    public String getInputWindow() {
        return inputWindow;
    }

    public void setInputWindow(String inputWindow) {
        this.inputWindow = inputWindow;
    }

    public Instant getGeneratedAt() {
        return generatedAt;
    }
}
