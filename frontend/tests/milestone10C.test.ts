import test from "node:test";
import assert from "node:assert/strict";
import {
  ALL_QUANTITY_UNITS,
  areUnitsCompatible,
  computeCompatibleDefaultQuantity,
  convertPricePerUnit,
  convertQuantity,
  getCompatibleUnits,
  getUnitDimension,
} from "../src/lib/quantityUnits";

test("all 8 quantity units map to explicit dimensions without cross-converting BAG or BOX", () => {
  assert.deepEqual(ALL_QUANTITY_UNITS, [
    "KG",
    "QUINTAL",
    "TON",
    "LITRE",
    "PIECE",
    "DOZEN",
    "BAG",
    "BOX",
  ]);
  assert.equal(getUnitDimension("KG"), "WEIGHT");
  assert.equal(getUnitDimension("QUINTAL"), "WEIGHT");
  assert.equal(getUnitDimension("TON"), "WEIGHT");
  assert.equal(getUnitDimension("PIECE"), "COUNT");
  assert.equal(getUnitDimension("DOZEN"), "COUNT");
  assert.equal(getUnitDimension("LITRE"), "VOLUME");
  assert.equal(getUnitDimension("BAG"), "PACKAGING_BAG");
  assert.equal(getUnitDimension("BOX"), "PACKAGING_BOX");

  assert.equal(areUnitsCompatible("KG", "QUINTAL"), true);
  assert.equal(areUnitsCompatible("PIECE", "DOZEN"), true);
  assert.equal(areUnitsCompatible("BAG", "KG"), false);
  assert.equal(areUnitsCompatible("BOX", "LITRE"), false);
  assert.equal(areUnitsCompatible("BAG", "BOX"), false);

  assert.deepEqual(getCompatibleUnits("BAG"), ["BAG"]);
  assert.deepEqual(getCompatibleUnits("QUINTAL"), ["KG", "QUINTAL", "TON"]);
});

test("convertQuantity and convertPricePerUnit convert compatible units accurately and reject invalid dimensions", () => {
  assert.equal(convertQuantity(2.5, "QUINTAL", "KG"), 250);
  assert.equal(convertQuantity(500, "KG", "TON"), 0.5);
  assert.equal(convertQuantity(3, "DOZEN", "PIECE"), 36);
  assert.equal(convertQuantity(10, "LITRE", "LITRE"), 10);

  assert.equal(convertPricePerUnit(2500, "QUINTAL", "KG"), 25);
  assert.equal(convertPricePerUnit(25, "KG", "QUINTAL"), 2500);
  assert.equal(convertPricePerUnit(120, "DOZEN", "PIECE"), 10);

  assert.throws(() => convertQuantity(5, "BAG", "KG"), /Incompatible units/);
  assert.throws(() => convertQuantity(5, "BOX", "PIECE"), /Incompatible units/);
  assert.throws(() => convertPricePerUnit(100, "BAG", "BOX"), /Incompatible price units/);
});

test("computeCompatibleDefaultQuantity avoids raw Math.min across mixed units", () => {
  // 2 QUINTAL (= 200 KG) supply vs 50 KG requirement -> min is 50 KG = 0.5 QUINTAL (never Math.min(2, 50))
  const weightMatch = computeCompatibleDefaultQuantity(2, "QUINTAL", 50, "KG");
  assert.deepEqual(weightMatch, {
    quantity: 0.5,
    unit: "QUINTAL",
    compatible: true,
  });

  // 10 BAG vs 50 KG -> incompatible, falls back safely to remaining supply bags with compatible=false
  const packagingMismatch = computeCompatibleDefaultQuantity(10, "BAG", 50, "KG");
  assert.deepEqual(packagingMismatch, {
    quantity: 10,
    unit: "BAG",
    compatible: false,
  });
});
