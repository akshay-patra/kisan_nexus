package com.kisannexus.farmers;

import jakarta.persistence.*;

import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(
    name = "cultivation_activities",
    indexes = {
        @Index(name = "idx_cultivation_activities_crop_date", columnList = "crop_id, activity_date")
    }
)
public class CultivationActivity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "crop_id", nullable = false)
    private FarmerCrop farmerCrop;

    @Column(name = "activity_date", nullable = false)
    private LocalDate activityDate;

    @Column(name = "activity_type", nullable = false, length = 40)
    private String activityType;

    @Column(name = "growth_stage", length = 30)
    private String growthStage;

    @Column(name = "description", nullable = false, length = 500)
    private String description;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public CultivationActivity() {
    }

    @PrePersist
    protected void onCreate() {
        createdAt = Instant.now();
    }

    public Long getId() { return id; }
    public FarmerCrop getFarmerCrop() { return farmerCrop; }
    public void setFarmerCrop(FarmerCrop farmerCrop) { this.farmerCrop = farmerCrop; }
    public LocalDate getActivityDate() { return activityDate; }
    public void setActivityDate(LocalDate activityDate) { this.activityDate = activityDate; }
    public String getActivityType() { return activityType; }
    public void setActivityType(String activityType) { this.activityType = activityType; }
    public String getGrowthStage() { return growthStage; }
    public void setGrowthStage(String growthStage) { this.growthStage = growthStage; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public Instant getCreatedAt() { return createdAt; }
}
