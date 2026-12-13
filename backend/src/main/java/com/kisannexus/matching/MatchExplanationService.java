package com.kisannexus.matching;

import com.kisannexus.common.enums.*;
import com.kisannexus.common.util.UnitConverter;
import com.kisannexus.farmers.dto.FarmerStage6Dtos.MatchFactorResultDto;
import com.kisannexus.requirements.BuyerRequirement;
import com.kisannexus.supply.SupplyListing;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;

@Service
public class MatchExplanationService {

    private final SmartMatchingProperties props;

    public MatchExplanationService(SmartMatchingProperties props) {
        this.props = props;
    }

    public record EvaluatedMatch(
            BigDecimal score,
            MatchTier tier,
            BigDecimal matchedQuantity,
            QuantityUnit matchedUnit,
            List<MatchFactorResultDto> factors,
            List<String> missingFields,
            List<String> recommendedNextActions,
            String summary,
            boolean sameProduct
    ) {
    }

    public EvaluatedMatch evaluate(SupplyListing supply, BuyerRequirement req, LocalDate today) {
        List<MatchFactorResultDto> factors = new ArrayList<>();
        List<String> missingFields = new ArrayList<>();
        List<String> actions = new ArrayList<>();

        // 1. Crop compatibility (mandatory baseline — mismatch prevents high score/strong tier)
        boolean sameProduct = Objects.equals(supply.getProduct().getId(), req.getProduct().getId())
                || normalize(supply.getProduct().getName()).equals(normalize(req.getProduct().getName()));
        double cropScore = sameProduct ? props.getCropWeight() : 0.0;
        factors.add(new MatchFactorResultDto(
                "CROP",
                props.getCropWeight(),
                round2(cropScore),
                sameProduct ? "COMPATIBLE" : "MISMATCH",
                sameProduct
                        ? "Supply produce (" + supply.getProduct().getName() + ") matches requirement (" + req.getProduct().getName() + ")"
                        : "Crop mismatch: supply is " + supply.getProduct().getName() + " while requirement asks for " + req.getProduct().getName()
        ));

        // 2. Quantity compatibility via UnitConverter
        BigDecimal availQty = supply.getUnreservedQuantity().max(BigDecimal.ZERO);
        BigDecimal reqQty = req.getRequestedQuantity();
        boolean unitsCompatible = UnitConverter.areCompatible(supply.getUnit(), req.getUnit());
        double qtyScore = 0.0;
        String qtyStatus;
        String qtyDetail;
        BigDecimal matchedQty = availQty;
        if (!unitsCompatible) {
            qtyStatus = "MISMATCH";
            qtyDetail = "Incompatible measurement units (" + supply.getUnit() + " vs " + req.getUnit() + ")";
            actions.add("Check if your lot unit (" + supply.getUnit() + ") aligns with buyer unit (" + req.getUnit() + ")");
        } else if (availQty.compareTo(BigDecimal.ZERO) <= 0) {
            qtyStatus = "MISMATCH";
            qtyDetail = "No unreserved quantity currently available";
            actions.add("Update remaining supply quantity before contacting the buyer");
        } else {
            BigDecimal availInReqUnit = UnitConverter.convert(availQty, supply.getUnit(), req.getUnit());
            matchedQty = availInReqUnit.min(reqQty);
            if (availInReqUnit.compareTo(reqQty) >= 0) {
                qtyScore = props.getQuantityWeight();
                qtyStatus = "COMPATIBLE";
                qtyDetail = "Available " + availInReqUnit.stripTrailingZeros().toPlainString() + " " + req.getUnit()
                        + " covers requested " + reqQty.stripTrailingZeros().toPlainString() + " " + req.getUnit();
            } else {
                double ratio = Math.min(1.0, availInReqUnit.doubleValue() / Math.max(0.001, reqQty.doubleValue()));
                qtyScore = ratio >= 0.5 ? props.getQuantityWeight() * 0.65 : Math.max(2.0, props.getQuantityWeight() * ratio * 0.5);
                qtyStatus = "PARTIAL";
                qtyDetail = "Available " + availInReqUnit.stripTrailingZeros().toPlainString() + " " + req.getUnit()
                        + " partially fills requested " + reqQty.stripTrailingZeros().toPlainString() + " " + req.getUnit();
                actions.add("Propose partial fulfilment of " + availInReqUnit.stripTrailingZeros().toPlainString() + " " + req.getUnit() + " in your inquiry");
            }
        }
        factors.add(new MatchFactorResultDto("QUANTITY", props.getQuantityWeight(), round2(qtyScore), qtyStatus, qtyDetail));

        // 3. Location compatibility (readable district/state text only — never GPS coordinates)
        String supplyLoc = trimToNull(supply.getLocation());
        String buyerLoc = trimToNull(req.getDeliveryLocation()) != null
                ? trimToNull(req.getDeliveryLocation())
                : trimToNull(req.getBuyer().getRegisteredLocation());
        double locScore = 0.0;
        String locStatus;
        String locDetail;
        if (supplyLoc == null || buyerLoc == null) {
            locStatus = "UNKNOWN";
            if (supplyLoc == null) missingFields.add("supplyLocation");
            if (buyerLoc == null) missingFields.add("buyerDeliveryLocation");
            locDetail = "Location details are incomplete (" + (supplyLoc == null ? "supply location missing" : "buyer delivery location missing") + ")";
            actions.add("Confirm pickup or delivery location clearly before quoting");
        } else {
            Set<String> sTokens = tokenizeLocation(supplyLoc);
            Set<String> bTokens = tokenizeLocation(buyerLoc);
            long overlap = sTokens.stream().filter(bTokens::contains).count();
            if (overlap >= 2 || normalize(supplyLoc).equals(normalize(buyerLoc))) {
                locScore = props.getLocationWeight();
                locStatus = "COMPATIBLE";
                locDetail = "Close regional alignment (" + supplyLoc + " ↔ " + buyerLoc + ")";
            } else if (overlap == 1) {
                locScore = props.getLocationWeight() * 0.65;
                locStatus = "PARTIAL";
                locDetail = "Same state/region overlap (" + supplyLoc + " ↔ " + buyerLoc + ")";
            } else {
                locScore = props.getLocationWeight() * 0.25;
                locStatus = "MISMATCH";
                locDetail = "Different delivery zones (" + supplyLoc + " vs " + buyerLoc + ")";
                actions.add("Verify transport feasibility to " + buyerLoc + " (" + (req.getDeliveryOrPickupMode() != null ? req.getDeliveryOrPickupMode() : "delivery terms") + ")");
            }
        }
        factors.add(new MatchFactorResultDto("LOCATION", props.getLocationWeight(), round2(locScore), locStatus, locDetail));

        // 4. Price compatibility (strictly normalized per unit and currency; missing price = UNKNOWN, 0 points)
        double priceScore = 0.0;
        String priceStatus;
        String priceDetail;
        boolean hasPriceBoundary = req.getTargetPriceMinPerUnit() != null
                || req.getTargetPriceMaxPerUnit() != null;
        if ((req.getTargetPricePerUnit() == null && !hasPriceBoundary)
                || supply.getExpectedPricePerUnit() == null) {
            priceStatus = "UNKNOWN";
            missingFields.add("requirementTargetPriceRange");
            priceDetail = "Buyer did not state a target price or price range — cannot score price fit";
            actions.add("Include your asking price clearly when sending an inquiry");
        } else if (!unitsCompatible) {
            priceStatus = "UNKNOWN";
            missingFields.add("comparablePriceUnits");
            priceDetail = "Price cannot be compared across incompatible units (" + supply.getUnit() + " vs " + req.getUnit() + ")";
        } else if (!Objects.equals(normalize(supply.getCurrency()), normalize(req.getCurrency()))) {
            priceStatus = "UNKNOWN";
            missingFields.add("matchingCurrency");
            priceDetail = "Currency mismatch (" + supply.getCurrency() + " vs " + req.getCurrency() + ")";
        } else {
            BigDecimal unitFactor = UnitConverter.convert(BigDecimal.ONE, req.getUnit(), supply.getUnit());
            BigDecimal supplyPriceInReqUnit = supply.getExpectedPricePerUnit().multiply(unitFactor).setScale(2, RoundingMode.HALF_UP);
            BigDecimal minimum = req.getTargetPriceMinPerUnit();
            BigDecimal maximum = req.getTargetPriceMaxPerUnit() != null
                    ? req.getTargetPriceMaxPerUnit()
                    : req.getTargetPricePerUnit();
            boolean aboveMinimum = minimum == null || supplyPriceInReqUnit.compareTo(minimum) >= 0;
            boolean belowMaximum = maximum == null || supplyPriceInReqUnit.compareTo(maximum) <= 0;
            if (aboveMinimum && belowMaximum) {
                priceScore = props.getPriceWeight();
                priceStatus = "COMPATIBLE";
                priceDetail = "Asking price " + supplyPriceInReqUnit + "/" + req.getUnit()
                        + " is within the buyer's stated price range";
            } else {
                BigDecimal boundary = maximum != null && supplyPriceInReqUnit.compareTo(maximum) > 0
                        ? maximum
                        : Objects.requireNonNull(minimum, "Minimum price boundary is required for an out-of-range price");
                BigDecimal difference = supplyPriceInReqUnit.subtract(boundary).abs();
                BigDecimal toleranceBase = boundary.max(BigDecimal.ONE);
                BigDecimal differencePct = difference.divide(toleranceBase, 4, RoundingMode.HALF_UP);
                if (differencePct.doubleValue() <= 0.10) {
                    priceScore = props.getPriceWeight() * 0.6;
                    priceStatus = "PARTIAL";
                    priceDetail = "Asking price " + supplyPriceInReqUnit + "/" + req.getUnit()
                            + " is close to the buyer's stated price range";
                    actions.add("Confirm whether the asking price can fit the buyer's stated price range");
                } else {
                    priceStatus = "MISMATCH";
                    priceDetail = "Asking price " + supplyPriceInReqUnit + "/" + req.getUnit()
                            + " is outside the buyer's stated price range";
                }
            }
        }
        factors.add(new MatchFactorResultDto("PRICE", props.getPriceWeight(), round2(priceScore), priceStatus, priceDetail));

        // 5. Variety compatibility
        String supplyVar = trimToNull(supply.getCropVariety());
        String reqVar = trimToNull(req.getVarietyPreference());
        double varietyScore = 0.0;
        String varietyStatus;
        String varietyDetail;
        if (supplyVar == null || reqVar == null) {
            varietyStatus = "UNKNOWN";
            if (supplyVar == null) missingFields.add("supplyVariety");
            if (reqVar == null) missingFields.add("requirementVarietyPreference");
            varietyDetail = reqVar == null
                    ? "Buyer did not specify a preferred variety"
                    : "Your supply listing does not specify crop variety (buyer prefers " + reqVar + ")";
            if (supplyVar == null && reqVar != null) {
                actions.add("Add your crop variety in Supply Details if it matches " + reqVar);
            }
        } else if (normalize(supplyVar).contains(normalize(reqVar)) || normalize(reqVar).contains(normalize(supplyVar))) {
            varietyScore = props.getVarietyWeight();
            varietyStatus = "COMPATIBLE";
            varietyDetail = "Variety \"" + supplyVar + "\" matches preference \"" + reqVar + "\"";
        } else {
            varietyStatus = "MISMATCH";
            varietyDetail = "Supply variety \"" + supplyVar + "\" differs from buyer preference \"" + reqVar + "\"";
        }
        factors.add(new MatchFactorResultDto("VARIETY", props.getVarietyWeight(), round2(varietyScore), varietyStatus, varietyDetail));

        // 6. Quality grade compatibility
        double qualScore = 0.0;
        String qualStatus;
        String qualDetail;
        if (supply.getQuality() == null || req.getMinQuality() == null) {
            qualStatus = "UNKNOWN";
            missingFields.add("qualityGrade");
            qualDetail = "Quality specification unavailable";
        } else {
            int sRank = gradeRank(supply.getQuality());
            int minRank = gradeRank(req.getMinQuality());
            int maxRank = req.getMaxQuality() != null ? gradeRank(req.getMaxQuality()) : 3;
            if (sRank >= minRank && sRank <= maxRank) {
                qualScore = props.getQualityWeight();
                qualStatus = "COMPATIBLE";
                qualDetail = "Supply Grade " + supply.getQuality() + " meets buyer requirement (min Grade " + req.getMinQuality() + ")";
            } else if (sRank == minRank - 1) {
                qualScore = props.getQualityWeight() * 0.4;
                qualStatus = "PARTIAL";
                qualDetail = "Supply Grade " + supply.getQuality() + " is one grade below requested min Grade " + req.getMinQuality();
                actions.add("Mention grade differences transparently when submitting inquiry");
            } else {
                qualStatus = "MISMATCH";
                qualDetail = "Supply Grade " + supply.getQuality() + " does not meet required Grade " + req.getMinQuality();
            }
        }
        factors.add(new MatchFactorResultDto("QUALITY", props.getQualityWeight(), round2(qualScore), qualStatus, qualDetail));

        // 7. Availability & harvest window compatibility
        double availScore = 0.0;
        String availStatus;
        String availDetail;
        if (supply.getAvailableFrom() == null || req.getRequiredBy() == null) {
            availStatus = "UNKNOWN";
            missingFields.add("availabilityDates");
            availDetail = "Availability or required-by date unavailable";
        } else if (supply.getAvailableFrom().isAfter(req.getRequiredBy())) {
            availStatus = "MISMATCH";
            availDetail = "Supply available from " + supply.getAvailableFrom() + " is after buyer required date " + req.getRequiredBy();
            actions.add("Check if harvest availability can meet " + req.getRequiredBy());
        } else if (supply.getAvailableUntil() != null && supply.getAvailableUntil().isBefore(today)) {
            availStatus = "MISMATCH";
            availDetail = "Supply availability window expired on " + supply.getAvailableUntil();
        } else {
            availScore = props.getAvailabilityWeight();
            availStatus = "COMPATIBLE";
            availDetail = "Available from " + supply.getAvailableFrom() + " aligns with required delivery date " + req.getRequiredBy();
        }
        factors.add(new MatchFactorResultDto("AVAILABILITY", props.getAvailabilityWeight(), round2(availScore), availStatus, availDetail));

        // Normalize percentage score over configured weight sum
        double earnedSum = cropScore + qtyScore + locScore + priceScore + varietyScore + qualScore + availScore;
        double normalizedPct = Math.min(100.0, Math.max(0.0, (earnedSum / props.totalConfiguredWeight()) * 100.0));

        // Rule: a crop mismatch NEVER becomes Strong/Good/Partial Match
        if (!sameProduct) {
            normalizedPct = Math.min(normalizedPct, Math.max(0.0, props.getPartialThreshold() - 5.0));
        }

        MatchTier tier;
        if (!sameProduct || !unitsCompatible || normalizedPct < props.getPartialThreshold()) {
            tier = MatchTier.NOT_SUITABLE;
        } else if (normalizedPct >= props.getStrongThreshold()) {
            tier = MatchTier.STRONG_MATCH;
        } else if (normalizedPct >= props.getGoodThreshold()) {
            tier = MatchTier.GOOD_MATCH;
        } else {
            tier = MatchTier.PARTIAL_MATCH;
        }

        if (supply.getVerificationStatus() == SupplyEvidenceStatus.EVIDENCE_ACCEPTED) {
            actions.add("Verified Harvest evidence is accepted — attach this supply in your inquiry");
        } else if (supply.getVerificationStatus() == SupplyEvidenceStatus.NOT_SUBMITTED) {
            actions.add("Submit Verified Harvest photos in Stage 5 to strengthen buyer confidence");
        }

        if (actions.isEmpty()) {
            actions.add("Send a direct supply inquiry quoting quantity and asking price");
        }

        StringBuilder summary = new StringBuilder();
        summary.append(tierLabel(tier)).append(": ");
        long compatibleCount = factors.stream().filter(f -> "COMPATIBLE".equals(f.status())).count();
        long unknownCount = factors.stream().filter(f -> "UNKNOWN".equals(f.status())).count();
        summary.append(compatibleCount).append(" factor(s) compatible");
        if (unknownCount > 0) {
            summary.append(", ").append(unknownCount).append(" factor(s) unavailable");
        }
        summary.append(".");

        return new EvaluatedMatch(
                BigDecimal.valueOf(normalizedPct).setScale(2, RoundingMode.HALF_UP),
                tier,
                matchedQty.compareTo(BigDecimal.ZERO) > 0 ? matchedQty : BigDecimal.ONE,
                unitsCompatible ? req.getUnit() : supply.getUnit(),
                factors,
                missingFields,
                actions.stream().distinct().toList(),
                summary.toString(),
                sameProduct
        );
    }

    private String tierLabel(MatchTier tier) {
        return switch (tier) {
            case STRONG_MATCH -> "Strong Match";
            case GOOD_MATCH -> "Good Match";
            case PARTIAL_MATCH -> "Partial Match";
            case NOT_SUITABLE -> "Not Suitable";
        };
    }

    private int gradeRank(QualityGrade g) {
        return switch (g) {
            case A -> 3;
            case B -> 2;
            case C -> 1;
        };
    }

    private Set<String> tokenizeLocation(String raw) {
        String[] parts = raw.toLowerCase(Locale.ROOT).split("[,\\s/\\-]+");
        Set<String> tokens = new HashSet<>();
        for (String p : parts) {
            String trimmed = p.trim();
            if (trimmed.length() >= 3 && !"india".equals(trimmed)) {
                tokens.add(trimmed);
            }
        }
        return tokens;
    }

    private String normalize(String v) {
        return v == null ? "" : v.trim().toLowerCase(Locale.ROOT);
    }

    private String trimToNull(String v) {
        if (v == null) return null;
        String t = v.trim();
        return t.isEmpty() ? null : t;
    }

    private double round2(double val) {
        return Math.round(val * 100.0) / 100.0;
    }
}
