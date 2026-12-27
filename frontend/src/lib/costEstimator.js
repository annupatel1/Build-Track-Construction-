// Transparent Indian residential construction estimator.
// Rates and material rules mirror backend ConstructionGuideService so the
// landing page calculator and the assistant quick guide quote the same bands.

export const MIN_AREA_SQFT = 50
export const MAX_AREA_SQFT = 500000

export const AREA_UNITS = [
  { id: 'sqft', factor: 1, label: 'Sq ft' },
  { id: 'gaj', factor: 9, label: 'Gaj (sq yd)' },
  { id: 'sqm', factor: 10.7639, label: 'Sq m' },
]

export const FINISH_QUALITIES = [
  { id: 'basic', label: 'Basic', rateLow: 1400, rateHigh: 1700 },
  { id: 'standard', label: 'Standard', rateLow: 1800, rateHigh: 2300 },
  { id: 'premium', label: 'Premium', rateLow: 2500, rateHigh: 3500 },
]

export const MATERIAL_RATES = {
  cementBagsPerSqFt: 0.42,
  steelKgPerSqFt: 4,
  sandCftPerSqFt: 1.75,
  aggregateCftPerSqFt: 1.35,
}

export function convertAreaToSqFt(area, unit = 'sqft') {
  const entry = AREA_UNITS.find((u) => u.id === unit)
  if (!entry) return NaN
  return Number(area) * entry.factor
}

export function estimateConstructionCost({
  area,
  unit = 'sqft',
  floors = 1,
  quality = 'standard',
} = {}) {
  const floorCount = Math.round(Number(floors))
  if (!Number.isFinite(floorCount) || floorCount < 1 || floorCount > 20) return null

  const rawPerFloor = convertAreaToSqFt(area, unit)
  if (!Number.isFinite(rawPerFloor) || rawPerFloor <= 0) return null

  const perFloorSqFt = Math.round(rawPerFloor * 100) / 100
  const totalSqFt = Math.round(perFloorSqFt * floorCount * 100) / 100
  if (totalSqFt < MIN_AREA_SQFT || totalSqFt > MAX_AREA_SQFT) return null

  const finish = FINISH_QUALITIES.find((q) => q.id === quality) || FINISH_QUALITIES[1]
  const suggestedRate = Math.round(((finish.rateLow + finish.rateHigh) / 2) / 50) * 50

  return {
    unit: AREA_UNITS.find((u) => u.id === unit)?.id || 'sqft',
    quality: finish.id,
    perFloorSqFt,
    floors: floorCount,
    totalSqFt,
    rateLow: finish.rateLow,
    rateHigh: finish.rateHigh,
    low: Math.round(totalSqFt * finish.rateLow),
    high: Math.round(totalSqFt * finish.rateHigh),
    suggestedRate,
    materials: {
      cementBags: Math.round(totalSqFt * MATERIAL_RATES.cementBagsPerSqFt),
      steelKg: Math.round(totalSqFt * MATERIAL_RATES.steelKgPerSqFt),
      sandCft: Math.round(totalSqFt * MATERIAL_RATES.sandCftPerSqFt),
      aggregateCft: Math.round(totalSqFt * MATERIAL_RATES.aggregateCftPerSqFt),
    },
  }
}
