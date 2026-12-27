import test from 'node:test'
import assert from 'node:assert/strict'
import {
  AREA_UNITS,
  FINISH_QUALITIES,
  MATERIAL_RATES,
  convertAreaToSqFt,
  estimateConstructionCost,
} from './costEstimator.js'

test('uses the same published rate bands and material rates as the assistant guide', () => {
  assert.deepEqual(
    FINISH_QUALITIES.map(({ id, rateLow, rateHigh }) => [id, rateLow, rateHigh]),
    [
      ['basic', 1400, 1700],
      ['standard', 1800, 2300],
      ['premium', 2500, 3500],
    ],
  )
  assert.deepEqual(MATERIAL_RATES, {
    cementBagsPerSqFt: 0.42,
    steelKgPerSqFt: 4,
    sandCftPerSqFt: 1.75,
    aggregateCftPerSqFt: 1.35,
  })
})

test('estimates a standard single-floor house from sq ft', () => {
  const result = estimateConstructionCost({ area: 1200, unit: 'sqft', floors: 1, quality: 'standard' })
  assert.equal(result.totalSqFt, 1200)
  assert.equal(result.low, 2160000)
  assert.equal(result.high, 2760000)
  assert.equal(result.suggestedRate, 2050)
  assert.deepEqual(result.materials, {
    cementBags: 504,
    steelKg: 4800,
    sandCft: 2100,
    aggregateCft: 1620,
  })
})

test('converts gaj and sq m and multiplies by floors', () => {
  assert.equal(convertAreaToSqFt(100, 'gaj'), 900)
  assert.equal(AREA_UNITS.find((u) => u.id === 'sqm').factor, 10.7639)

  const gaj = estimateConstructionCost({ area: 100, unit: 'gaj', floors: 2, quality: 'basic' })
  assert.equal(gaj.perFloorSqFt, 900)
  assert.equal(gaj.totalSqFt, 1800)
  assert.equal(gaj.low, 1800 * 1400)
  assert.equal(gaj.high, 1800 * 1700)
  assert.equal(gaj.suggestedRate, 1550)
  assert.equal(gaj.materials.cementBags, 756)
  assert.equal(gaj.materials.steelKg, 7200)
  assert.equal(gaj.materials.sandCft, 3150)
  assert.equal(gaj.materials.aggregateCft, 2430)

  const sqm = estimateConstructionCost({ area: 100, unit: 'sqm', floors: 1, quality: 'premium' })
  assert.equal(sqm.perFloorSqFt, 1076.39)
  assert.equal(sqm.totalSqFt, 1076.39)
  assert.equal(sqm.suggestedRate, 3000)
  assert.equal(sqm.low, Math.round(1076.39 * 2500))
  assert.equal(sqm.high, Math.round(1076.39 * 3500))
})

test('rejects missing, out-of-range and unknown inputs', () => {
  assert.equal(estimateConstructionCost({}), null)
  assert.equal(estimateConstructionCost({ area: '' }), null)
  assert.equal(estimateConstructionCost({ area: 0 }), null)
  assert.equal(estimateConstructionCost({ area: -100 }), null)
  assert.equal(estimateConstructionCost({ area: 49 }), null)
  assert.equal(estimateConstructionCost({ area: 500001 }), null)
  assert.equal(estimateConstructionCost({ area: 1000, floors: 0 }), null)
  assert.equal(estimateConstructionCost({ area: 1000, floors: 21 }), null)
  assert.equal(estimateConstructionCost({ area: 1000, unit: 'acre' }), null)
})
