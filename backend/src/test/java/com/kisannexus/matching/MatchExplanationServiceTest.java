package com.kisannexus.matching;

import com.kisannexus.common.enums.QualityGrade;
import com.kisannexus.common.enums.QuantityUnit;
import com.kisannexus.common.enums.SupplyEvidenceStatus;
import com.kisannexus.requirements.BuyerRequirement;
import com.kisannexus.products.Product;
import com.kisannexus.supply.SupplyListing;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MatchExplanationServiceTest {

    private final MatchExplanationService service = new MatchExplanationService(new SmartMatchingProperties());

    @Test
    void priceRangeProducesCompatiblePartialAndMismatchReasons() {
        BuyerRequirement requirement = requirement();

        assertEquals("COMPATIBLE", priceFactor(requirement, new BigDecimal("18.00"), LocalDate.now()).status());
        assertEquals("PARTIAL", priceFactor(requirement, new BigDecimal("21.00"), LocalDate.now()).status());
        assertEquals("MISMATCH", priceFactor(requirement, new BigDecimal("23.00"), LocalDate.now()).status());
    }

    private MatchExplanationService.EvaluatedMatch evaluate(
            BuyerRequirement requirement,
            BigDecimal askingPrice,
            LocalDate today
    ) {
        SupplyListing supply = new SupplyListing();
        supply.setProduct(requirement.getProduct());
        supply.setQuantityAvailable(new BigDecimal("20.000"));
        supply.setQuantityReserved(BigDecimal.ZERO);
        supply.setUnit(QuantityUnit.KG);
        supply.setExpectedPricePerUnit(askingPrice);
        supply.setQuality(QualityGrade.A);
        supply.setLocation("Nashik, Maharashtra");
        supply.setAvailableFrom(today);
        supply.setVerificationStatus(SupplyEvidenceStatus.NOT_SUBMITTED);
        return service.evaluate(supply, requirement, today);
    }

    private com.kisannexus.farmers.dto.FarmerStage6Dtos.MatchFactorResultDto priceFactor(
            BuyerRequirement requirement,
            BigDecimal askingPrice,
            LocalDate today
    ) {
        return evaluate(requirement, askingPrice, today).factors().stream()
                .filter(factor -> "PRICE".equals(factor.factor()))
                .findFirst()
                .orElseThrow();
    }

    private BuyerRequirement requirement() {
        Product product = new Product();
        product.setName("Test Tomatoes");

        BuyerRequirement requirement = new BuyerRequirement();
        requirement.setProduct(product);
        requirement.setRequestedQuantity(new BigDecimal("10.000"));
        requirement.setUnit(QuantityUnit.KG);
        requirement.setMinQuality(QualityGrade.A);
        requirement.setDeliveryLocation("Nashik, Maharashtra");
        requirement.setRequiredBy(LocalDate.now().plusDays(5));
        requirement.setTargetPriceMinPerUnit(new BigDecimal("10.00"));
        requirement.setTargetPriceMaxPerUnit(new BigDecimal("20.00"));
        return requirement;
    }
}
