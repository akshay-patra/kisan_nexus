package com.kisannexus.common.util;

import com.kisannexus.common.enums.QuantityUnit;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;

/**
 * Converts compatible quantity units centrally so incompatible units are never compared raw.
 */
public final class UnitConverter {

    private static final Map<QuantityUnit, BigDecimal> WEIGHT_TO_KG = Map.of(
            QuantityUnit.KG, BigDecimal.ONE,
            QuantityUnit.QUINTAL, new BigDecimal("100"),
            QuantityUnit.TON, new BigDecimal("1000")
    );

    private static final Map<QuantityUnit, BigDecimal> COUNT_TO_PIECE = Map.of(
            QuantityUnit.PIECE, BigDecimal.ONE,
            QuantityUnit.DOZEN, new BigDecimal("12")
    );

    private UnitConverter() {
    }

    /**
     * Returns true when both units belong to the same convertible family or are identical.
     */
    public static boolean areCompatible(QuantityUnit from, QuantityUnit to) {
        if (from == null || to == null) {
            return false;
        }
        if (from == to) {
            return true;
        }
        
        return (WEIGHT_TO_KG.containsKey(from) && WEIGHT_TO_KG.containsKey(to))
                || (COUNT_TO_PIECE.containsKey(from) && COUNT_TO_PIECE.containsKey(to));
    }

    /**
     * Converts a quantity from one unit to a compatible target unit.
     */
    public static BigDecimal convert(BigDecimal quantity, QuantityUnit from, QuantityUnit to) {
        if (quantity == null) {
            throw new IllegalArgumentException("Quantity is required");
        }
        if (!areCompatible(from, to)) {
            throw new IllegalArgumentException("Incompatible units: cannot convert " + from + " to " + to);
        }
        if (from == to) {
            return quantity.setScale(3, RoundingMode.HALF_UP);
        }
        Map<QuantityUnit, BigDecimal> family = WEIGHT_TO_KG.containsKey(from) ? WEIGHT_TO_KG : COUNT_TO_PIECE;
        BigDecimal inBase = quantity.multiply(family.get(from));
        return inBase.divide(family.get(to), 3, RoundingMode.HALF_UP);
    }
}
