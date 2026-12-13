package com.kisannexus.common.util;

import com.kisannexus.common.enums.QuantityUnit;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.Map;

/**
 * Converts compatible quantity units centrally so incompatible units are never compared raw.
 */
public final class UnitConverter {

    /**
     * Explicit physical/packaging dimension for each supported {@link QuantityUnit}.
     * BAG and BOX represent distinct packaging containers and must never be silently
     * converted to weight or volume without an explicit package quantity definition.
     */
    public enum UnitDimension {
        WEIGHT,
        COUNT,
        VOLUME,
        PACKAGING_BAG,
        PACKAGING_BOX
    }

    private static final MathContext PRICE_MATH_CONTEXT = new MathContext(12, RoundingMode.HALF_UP);

    private static final Map<QuantityUnit, BigDecimal> WEIGHT_TO_KG = Map.of(
            QuantityUnit.KG, BigDecimal.ONE,
            QuantityUnit.QUINTAL, new BigDecimal("100"),
            QuantityUnit.TON, new BigDecimal("1000")
    );

    private static final Map<QuantityUnit, BigDecimal> COUNT_TO_PIECE = Map.of(
            QuantityUnit.PIECE, BigDecimal.ONE,
            QuantityUnit.DOZEN, new BigDecimal("12")
    );

    private static final Map<QuantityUnit, BigDecimal> VOLUME_TO_LITRE = Map.of(
            QuantityUnit.LITRE, BigDecimal.ONE
    );

    private UnitConverter() {
    }

    /**
     * Returns the canonical dimension for the supplied unit.
     */
    public static UnitDimension dimensionOf(QuantityUnit unit) {
        if (unit == null) {
            throw new IllegalArgumentException("Quantity unit is required");
        }
        return switch (unit) {
            case KG, QUINTAL, TON -> UnitDimension.WEIGHT;
            case PIECE, DOZEN -> UnitDimension.COUNT;
            case LITRE -> UnitDimension.VOLUME;
            case BAG -> UnitDimension.PACKAGING_BAG;
            case BOX -> UnitDimension.PACKAGING_BOX;
        };
    }

    /**
     * Returns true when both units belong to the same convertible dimension.
     */
    public static boolean areCompatible(QuantityUnit from, QuantityUnit to) {
        if (from == null || to == null) {
            return false;
        }
        return dimensionOf(from) == dimensionOf(to);
    }

    private static BigDecimal factorInBaseUnit(QuantityUnit unit) {
        UnitDimension dim = dimensionOf(unit);
        return switch (dim) {
            case WEIGHT -> WEIGHT_TO_KG.get(unit);
            case COUNT -> COUNT_TO_PIECE.get(unit);
            case VOLUME -> VOLUME_TO_LITRE.get(unit);
            case PACKAGING_BAG, PACKAGING_BOX -> BigDecimal.ONE;
        };
    }

    /**
     * Converts a quantity from one unit to a compatible target unit.
     */
    public static BigDecimal convert(BigDecimal quantity, QuantityUnit from, QuantityUnit to) {
        if (quantity == null) {
            throw new IllegalArgumentException("Quantity is required");
        }
        if (!areCompatible(from, to)) {
            throw new IllegalArgumentException(
                    "Incompatible units (" + dimensionOfOrUnknown(from) + " vs " + dimensionOfOrUnknown(to)
                            + "): cannot convert " + from + " to " + to
            );
        }
        if (from == to) {
            return quantity.setScale(3, RoundingMode.HALF_UP);
        }
        BigDecimal inBase = quantity.multiply(factorInBaseUnit(from));
        return inBase.divide(factorInBaseUnit(to), 3, RoundingMode.HALF_UP);
    }

    /**
     * Converts a per-unit monetary price between compatible units
     * (e.g., ₹2500/QUINTAL -> ₹25.00/KG, ₹120/DOZEN -> ₹10.00/PIECE).
     */
    public static BigDecimal convertPricePerUnit(BigDecimal pricePerFromUnit, QuantityUnit from, QuantityUnit to) {
        if (pricePerFromUnit == null) {
            throw new IllegalArgumentException("Price is required");
        }
        if (!areCompatible(from, to)) {
            throw new IllegalArgumentException(
                    "Incompatible price units (" + dimensionOfOrUnknown(from) + " vs " + dimensionOfOrUnknown(to)
                            + "): cannot convert price from " + from + " to " + to
            );
        }
        if (from == to) {
            return pricePerFromUnit.setScale(2, RoundingMode.HALF_UP);
        }
        BigDecimal scaled = pricePerFromUnit.multiply(factorInBaseUnit(to), PRICE_MATH_CONTEXT);
        return scaled.divide(factorInBaseUnit(from), 2, RoundingMode.HALF_UP);
    }

    private static String dimensionOfOrUnknown(QuantityUnit unit) {
        return unit == null ? "UNKNOWN" : dimensionOf(unit).name();
    }
}
