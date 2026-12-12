package com.kisannexus.products;

import com.kisannexus.common.enums.QualityGrade;
import com.kisannexus.common.enums.QuantityUnit;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(
    name = "products",
    indexes = {
        @Index(name = "idx_products_category_active", columnList = "category, active")
    }
)
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 150)
    private String name;

    @Column(length = 150)
    private String category;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "base_unit", nullable = false, length = 20)
    private QuantityUnit baseUnit = QuantityUnit.KG;

    @Column(length = 100)
    private String variety;

    @Enumerated(EnumType.STRING)
    @Column(name = "default_grade", length = 20)
    private QualityGrade defaultGrade;

    @Column(nullable = false)
    private Boolean active = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public Product() {
    }

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
        if (active == null) {
            active = true;
        }
        if (baseUnit == null) {
            baseUnit = QuantityUnit.KG;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public Boolean getActive() {
        return active;
    }

    public void setActive(Boolean active) {
        this.active = active;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public QuantityUnit getBaseUnit() {
        return baseUnit;
    }

    public void setBaseUnit(QuantityUnit baseUnit) {
        this.baseUnit = baseUnit;
    }

    public String getVariety() {
        return variety;
    }

    public void setVariety(String variety) {
        this.variety = variety;
    }

    public QualityGrade getDefaultGrade() {
        return defaultGrade;
    }

    public void setDefaultGrade(QualityGrade defaultGrade) {
        this.defaultGrade = defaultGrade;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}