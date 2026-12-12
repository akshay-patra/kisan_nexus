package com.kisannexus.matching;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "app.matching")
public class SmartMatchingProperties {

    private int cropWeight = 25;
    private int quantityWeight = 20;
    private int locationWeight = 15;
    private int priceWeight = 15;
    private int varietyWeight = 10;
    private int qualityWeight = 10;
    private int availabilityWeight = 5;

    private double strongThreshold = 80.0;
    private double goodThreshold = 60.0;
    private double partialThreshold = 35.0;

    public int getCropWeight() { return cropWeight; }
    public void setCropWeight(int cropWeight) { this.cropWeight = cropWeight; }
    public int getQuantityWeight() { return quantityWeight; }
    public void setQuantityWeight(int quantityWeight) { this.quantityWeight = quantityWeight; }
    public int getLocationWeight() { return locationWeight; }
    public void setLocationWeight(int locationWeight) { this.locationWeight = locationWeight; }
    public int getPriceWeight() { return priceWeight; }
    public void setPriceWeight(int priceWeight) { this.priceWeight = priceWeight; }
    public int getVarietyWeight() { return varietyWeight; }
    public void setVarietyWeight(int varietyWeight) { this.varietyWeight = varietyWeight; }
    public int getQualityWeight() { return qualityWeight; }
    public void setQualityWeight(int qualityWeight) { this.qualityWeight = qualityWeight; }
    public int getAvailabilityWeight() { return availabilityWeight; }
    public void setAvailabilityWeight(int availabilityWeight) { this.availabilityWeight = availabilityWeight; }

    public double getStrongThreshold() { return strongThreshold; }
    public void setStrongThreshold(double strongThreshold) { this.strongThreshold = strongThreshold; }
    public double getGoodThreshold() { return goodThreshold; }
    public void setGoodThreshold(double goodThreshold) { this.goodThreshold = goodThreshold; }
    public double getPartialThreshold() { return partialThreshold; }
    public void setPartialThreshold(double partialThreshold) { this.partialThreshold = partialThreshold; }

    public int totalConfiguredWeight() {
        int sum = cropWeight + quantityWeight + locationWeight + priceWeight
                + varietyWeight + qualityWeight + availabilityWeight;
        return sum > 0 ? sum : 100;
    }
}
