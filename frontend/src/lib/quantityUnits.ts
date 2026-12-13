export const ALL_QUANTITY_UNITS = [
  "KG",
  "QUINTAL",
  "TON",
  "LITRE",
  "PIECE",
  "DOZEN",
  "BAG",
  "BOX",
] as const;

export type QuantityUnit = (typeof ALL_QUANTITY_UNITS)[number];

export type UnitDimension =
  | "WEIGHT"
  | "COUNT"
  | "VOLUME"
  | "PACKAGING_BAG"
  | "PACKAGING_BOX";

const UNIT_DIMENSIONS: Record<QuantityUnit, UnitDimension> = {
  KG: "WEIGHT",
  QUINTAL: "WEIGHT",
  TON: "WEIGHT",
  PIECE: "COUNT",
  DOZEN: "COUNT",
  LITRE: "VOLUME",
  BAG: "PACKAGING_BAG",
  BOX: "PACKAGING_BOX",
};

const BASE_FACTORS: Record<QuantityUnit, number> = {
  KG: 1,
  QUINTAL: 100,
  TON: 1000,
  PIECE: 1,
  DOZEN: 12,
  LITRE: 1,
  BAG: 1,
  BOX: 1,
};

export function isQuantityUnit(value: string | null | undefined): value is QuantityUnit {
  return typeof value === "string" && value in UNIT_DIMENSIONS;
}

export function getUnitDimension(unit: QuantityUnit): UnitDimension {
  return UNIT_DIMENSIONS[unit];
}

export function areUnitsCompatible(
  from: QuantityUnit | string | null | undefined,
  to: QuantityUnit | string | null | undefined
): boolean {
  if (!isQuantityUnit(from) || !isQuantityUnit(to)) {
    return false;
  }
  return UNIT_DIMENSIONS[from] === UNIT_DIMENSIONS[to];
}

function roundToScale(value: number, scale: number): number {
  const factor = 10 ** scale;
  return Math.round((value + Number.EPSILON) * factor) / factor;
}

/**
 * Converts quantities strictly within compatible physical/count/volume dimensions.
 * Throws on incompatible dimensions (e.g., BAG/BOX vs KG or LITRE vs PIECE).
 */
export function convertQuantity(
  quantity: number,
  from: QuantityUnit,
  to: QuantityUnit
): number {
  if (!Number.isFinite(quantity)) {
    throw new Error("Quantity must be a finite number");
  }
  if (!areUnitsCompatible(from, to)) {
    throw new Error(
      `Incompatible units (${UNIT_DIMENSIONS[from]} vs ${UNIT_DIMENSIONS[to]}): cannot convert ${from} to ${to}`
    );
  }
  if (from === to) {
    return roundToScale(quantity, 3);
  }
  const inBase = quantity * BASE_FACTORS[from];
  return roundToScale(inBase / BASE_FACTORS[to], 3);
}

/**
 * Converts a per-unit price between compatible units (e.g., 2500 INR/QUINTAL -> 25 INR/KG).
 */
export function convertPricePerUnit(
  pricePerFromUnit: number,
  from: QuantityUnit,
  to: QuantityUnit
): number {
  if (!Number.isFinite(pricePerFromUnit)) {
    throw new Error("Price must be a finite number");
  }
  if (!areUnitsCompatible(from, to)) {
    throw new Error(
      `Incompatible price units (${UNIT_DIMENSIONS[from]} vs ${UNIT_DIMENSIONS[to]}): cannot convert price from ${from} to ${to}`
    );
  }
  if (from === to) {
    return roundToScale(pricePerFromUnit, 2);
  }
  return roundToScale((pricePerFromUnit * BASE_FACTORS[to]) / BASE_FACTORS[from], 2);
}

/**
 * Safely determines the minimum of two quantities only when units are dimension-compatible.
 * Never runs Math.min directly on incompatible units.
 */
export function computeCompatibleDefaultQuantity(
  supplyRemainingQty: number,
  supplyUnit: QuantityUnit,
  requirementQty: number,
  requirementUnit: QuantityUnit
): { quantity: number; unit: QuantityUnit; compatible: boolean } {
  if (!areUnitsCompatible(supplyUnit, requirementUnit)) {
    return {
      quantity: roundToScale(supplyRemainingQty, 3),
      unit: supplyUnit,
      compatible: false,
    };
  }
  const reqInSupplyUnit = convertQuantity(requirementQty, requirementUnit, supplyUnit);
  return {
    quantity: roundToScale(Math.min(supplyRemainingQty, reqInSupplyUnit), 3),
    unit: supplyUnit,
    compatible: true,
  };
}

export function getCompatibleUnits(unit: QuantityUnit | string | null | undefined): QuantityUnit[] {
  if (!isQuantityUnit(unit)) {
    return [...ALL_QUANTITY_UNITS];
  }
  const dim = UNIT_DIMENSIONS[unit];
  return ALL_QUANTITY_UNITS.filter((u) => UNIT_DIMENSIONS[u] === dim);
}
