package com.kisannexus.common.util;

import com.kisannexus.common.enums.QuantityUnit;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class UnitConverterTest {

    @Test
    void dimensionsAndCompatibilityRespectAllEightUnits() {
        assertEquals(UnitConverter.UnitDimension.WEIGHT, UnitConverter.dimensionOf(QuantityUnit.KG));
        assertEquals(UnitConverter.UnitDimension.WEIGHT, UnitConverter.dimensionOf(QuantityUnit.QUINTAL));
        assertEquals(UnitConverter.UnitDimension.WEIGHT, UnitConverter.dimensionOf(QuantityUnit.TON));
        assertEquals(UnitConverter.UnitDimension.COUNT, UnitConverter.dimensionOf(QuantityUnit.PIECE));
        assertEquals(UnitConverter.UnitDimension.COUNT, UnitConverter.dimensionOf(QuantityUnit.DOZEN));
        assertEquals(UnitConverter.UnitDimension.VOLUME, UnitConverter.dimensionOf(QuantityUnit.LITRE));
        assertEquals(UnitConverter.UnitDimension.PACKAGING_BAG, UnitConverter.dimensionOf(QuantityUnit.BAG));
        assertEquals(UnitConverter.UnitDimension.PACKAGING_BOX, UnitConverter.dimensionOf(QuantityUnit.BOX));

        assertTrue(UnitConverter.areCompatible(QuantityUnit.KG, QuantityUnit.QUINTAL));
        assertTrue(UnitConverter.areCompatible(QuantityUnit.QUINTAL, QuantityUnit.TON));
        assertTrue(UnitConverter.areCompatible(QuantityUnit.PIECE, QuantityUnit.DOZEN));
        assertTrue(UnitConverter.areCompatible(QuantityUnit.LITRE, QuantityUnit.LITRE));
        assertTrue(UnitConverter.areCompatible(QuantityUnit.BAG, QuantityUnit.BAG));
        assertTrue(UnitConverter.areCompatible(QuantityUnit.BOX, QuantityUnit.BOX));

        assertFalse(UnitConverter.areCompatible(QuantityUnit.BAG, QuantityUnit.KG));
        assertFalse(UnitConverter.areCompatible(QuantityUnit.BOX, QuantityUnit.KG));
        assertFalse(UnitConverter.areCompatible(QuantityUnit.BAG, QuantityUnit.BOX));
        assertFalse(UnitConverter.areCompatible(QuantityUnit.BAG, QuantityUnit.LITRE));
        assertFalse(UnitConverter.areCompatible(QuantityUnit.LITRE, QuantityUnit.KG));
        assertFalse(UnitConverter.areCompatible(QuantityUnit.PIECE, QuantityUnit.KG));
    }

    @Test
    void convertsQuantitiesAndPricesAcrossCompatibleDimensionsOnly() {
        assertEquals(new BigDecimal("250.000"), UnitConverter.convert(new BigDecimal("2.5"), QuantityUnit.QUINTAL, QuantityUnit.KG));
        assertEquals(new BigDecimal("0.250"), UnitConverter.convert(new BigDecimal("250"), QuantityUnit.KG, QuantityUnit.TON));
        assertEquals(new BigDecimal("10.000"), UnitConverter.convert(new BigDecimal("1"), QuantityUnit.TON, QuantityUnit.QUINTAL));
        assertEquals(new BigDecimal("24.000"), UnitConverter.convert(new BigDecimal("2"), QuantityUnit.DOZEN, QuantityUnit.PIECE));
        assertEquals(new BigDecimal("1.500"), UnitConverter.convert(new BigDecimal("18"), QuantityUnit.PIECE, QuantityUnit.DOZEN));
        assertEquals(new BigDecimal("15.000"), UnitConverter.convert(new BigDecimal("15"), QuantityUnit.LITRE, QuantityUnit.LITRE));
        assertEquals(new BigDecimal("8.000"), UnitConverter.convert(new BigDecimal("8"), QuantityUnit.BAG, QuantityUnit.BAG));
        assertEquals(new BigDecimal("4.000"), UnitConverter.convert(new BigDecimal("4"), QuantityUnit.BOX, QuantityUnit.BOX));

        assertEquals(new BigDecimal("25.00"), UnitConverter.convertPricePerUnit(new BigDecimal("2500.00"), QuantityUnit.QUINTAL, QuantityUnit.KG));
        assertEquals(new BigDecimal("2500.00"), UnitConverter.convertPricePerUnit(new BigDecimal("25.00"), QuantityUnit.KG, QuantityUnit.QUINTAL));
        assertEquals(new BigDecimal("10.00"), UnitConverter.convertPricePerUnit(new BigDecimal("120.00"), QuantityUnit.DOZEN, QuantityUnit.PIECE));
        assertEquals(new BigDecimal("120.00"), UnitConverter.convertPricePerUnit(new BigDecimal("10.00"), QuantityUnit.PIECE, QuantityUnit.DOZEN));

        assertThrows(IllegalArgumentException.class, () -> UnitConverter.convert(BigDecimal.TEN, QuantityUnit.BAG, QuantityUnit.KG));
        assertThrows(IllegalArgumentException.class, () -> UnitConverter.convert(BigDecimal.TEN, QuantityUnit.BOX, QuantityUnit.LITRE));
        assertThrows(IllegalArgumentException.class, () -> UnitConverter.convert(BigDecimal.TEN, QuantityUnit.BAG, QuantityUnit.BOX));
        assertThrows(IllegalArgumentException.class, () -> UnitConverter.convertPricePerUnit(BigDecimal.TEN, QuantityUnit.BOX, QuantityUnit.KG));
    }
}
