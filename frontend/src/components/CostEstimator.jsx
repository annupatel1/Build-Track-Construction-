import { useMemo, useState } from 'react'
import { Calculator, ShieldCheck } from 'lucide-react'
import { useT } from '../i18n/LanguageContext'
import { formatINRShort, formatNumber } from '../lib/format'
import {
  AREA_UNITS,
  FINISH_QUALITIES,
  estimateConstructionCost,
} from '../lib/costEstimator'

const QUALITY_LABEL = Object.fromEntries(FINISH_QUALITIES.map((q) => [q.id, q.label]))

const formatINRWhole = (n) =>
  new Intl.NumberFormat('en-IN', {
    style: 'currency',
    currency: 'INR',
    maximumFractionDigits: 0,
  }).format(Math.round(Number(n) || 0))

function MaterialStat({ label, value }) {
  return (
    <div className="rounded-xl border border-ink-200 bg-white px-3 py-2">
      <p className="text-[11px] text-ink-600">{label}</p>
      <p className="mt-0.5 text-xs font-semibold text-ink-900">{value}</p>
    </div>
  )
}

export default function CostEstimator({
  projectArea,
  onUseRate,
  action,
  defaultArea = 1200,
  defaultQuality = 'standard',
  className = '',
}) {
  const { t } = useT()
  const fixedArea = projectArea !== undefined && projectArea !== null

  const [area, setArea] = useState(String(defaultArea))
  const [unit, setUnit] = useState('sqft')
  const [floors, setFloors] = useState(1)
  const [quality, setQuality] = useState(defaultQuality)

  const result = useMemo(
    () => estimateConstructionCost({
      area: fixedArea ? projectArea : area,
      unit: fixedArea ? 'sqft' : unit,
      floors: fixedArea ? 1 : floors,
      quality,
    }),
    [fixedArea, projectArea, area, unit, floors, quality],
  )

  return (
    <div
      className={`rounded-3xl border border-ink-200 bg-white p-5 shadow-sm sm:p-6 ${className}`}
      aria-label={t('Transparent cost estimator')}
    >
      <div className="flex flex-wrap items-center justify-between gap-2">
        <p className="flex items-center gap-2 text-sm font-semibold text-ink-900">
          <span className="flex h-8 w-8 items-center justify-center rounded-xl bg-brand-50 text-brand-700">
            <Calculator className="h-4 w-4" />
          </span>
          {t('Transparent cost estimator')}
        </p>
        <span className="inline-flex items-center gap-1.5 rounded-full bg-ink-50 px-2.5 py-1 text-[11px] font-medium text-ink-600">
          <ShieldCheck className="h-3.5 w-3.5" />
          {t('Rough range, not a quote')}
        </span>
      </div>

      {fixedArea ? (
        <div className="mt-4 flex flex-wrap items-center justify-between gap-2 rounded-xl bg-ink-50 px-3.5 py-2.5 text-sm">
          <span className="text-ink-600">{t('Built-up area')}</span>
          <span className="font-semibold text-ink-900">
            {result
              ? `${formatNumber(result.totalSqFt)} ${t('sq ft')}`
              : t('From your form')}
          </span>
        </div>
      ) : (
        <div className="mt-4 grid gap-3 sm:grid-cols-[1.3fr_0.9fr_0.7fr]">
          <label className="block">
            <span className="mb-1.5 block text-xs font-medium text-ink-700">{t('Area per floor')}</span>
            <input
              type="number"
              inputMode="decimal"
              min="1"
              step="any"
              value={area}
              onChange={(e) => setArea(e.target.value)}
              className="h-11 w-full rounded-xl border border-field bg-white px-3 text-sm text-ink-900 placeholder:text-ink-400 focus:border-brand-400 focus:outline-none focus:ring-2 focus:ring-brand-400"
            />
          </label>
          <label className="block">
            <span className="mb-1.5 block text-xs font-medium text-ink-700">{t('Unit')}</span>
            <select
              value={unit}
              onChange={(e) => setUnit(e.target.value)}
              className="h-11 w-full rounded-xl border border-field bg-white px-3 text-sm text-ink-900 focus:border-brand-400 focus:outline-none focus:ring-2 focus:ring-brand-400"
            >
              {AREA_UNITS.map((u) => (
                <option key={u.id} value={u.id}>{t(u.label)}</option>
              ))}
            </select>
          </label>
          <label className="block">
            <span className="mb-1.5 block text-xs font-medium text-ink-700">{t('Floors')}</span>
            <input
              type="number"
              inputMode="numeric"
              min="1"
              max="20"
              step="1"
              value={floors}
              onChange={(e) => setFloors(e.target.value)}
              className="h-11 w-full rounded-xl border border-field bg-white px-3 text-sm text-ink-900 focus:border-brand-400 focus:outline-none focus:ring-2 focus:ring-brand-400"
            />
          </label>
        </div>
      )}

      <div className="mt-4">
        <p className="mb-1.5 text-xs font-medium text-ink-700">{t('Finish quality')}</p>
        <div className="grid gap-2 sm:grid-cols-3" role="group" aria-label={t('Finish quality')}>
          {FINISH_QUALITIES.map((q) => {
            const selected = quality === q.id
            return (
              <button
                key={q.id}
                type="button"
                aria-pressed={selected}
                onClick={() => setQuality(q.id)}
                className={`rounded-xl border px-3 py-2 text-left transition-colors focus:outline-none focus-visible:ring-2 focus-visible:ring-brand-400 ${
                  selected
                    ? 'border-brand-600 bg-brand-50 ring-1 ring-brand-600'
                    : 'border-field bg-white hover:border-brand-400 hover:bg-ink-50'
                }`}
              >
                <span className={`block text-xs font-semibold ${selected ? 'text-brand-800' : 'text-ink-800'}`}>
                  {t(q.label)}
                </span>
                <span className="mt-0.5 block text-[11px] text-ink-600">
                  ₹{formatNumber(q.rateLow)}–{formatNumber(q.rateHigh)}/{t('sq ft')}
                </span>
              </button>
            )
          })}
        </div>
      </div>

      <div className="mt-4 rounded-2xl border border-brand-200 bg-brand-50 p-4 sm:p-5" aria-live="polite">
        {!result ? (
          <p className="text-sm text-ink-600">
            {fixedArea
              ? t('Enter the project area to see a range.')
              : t('Enter an area between 50 and 500,000 sq ft.')}
          </p>
        ) : (
          <>
            <div className="flex flex-wrap items-start justify-between gap-3">
              <div>
                <p className="text-xs font-medium uppercase tracking-wide text-ink-600">
                  {t('Estimated construction cost')}
                </p>
                <p className="mt-1 text-2xl font-semibold tracking-tight text-ink-900 sm:text-3xl">
                  {formatINRWhole(result.low)} – {formatINRWhole(result.high)}
                </p>
                <p className="mt-1 text-xs text-ink-600">
                  {t('About {low} to {high}', {
                    low: formatINRShort(result.low),
                    high: formatINRShort(result.high),
                  })}
                </p>
              </div>
              <span className="rounded-full bg-white px-2.5 py-1 text-[11px] font-semibold text-brand-800 ring-1 ring-brand-200">
                {t(QUALITY_LABEL[result.quality])}
              </span>
            </div>
            <p className="mt-2 text-xs leading-5 text-ink-600">
              {formatNumber(result.totalSqFt)} {t('sq ft')} × ₹{formatNumber(result.rateLow)}–₹{formatNumber(result.rateHigh)} / {t('sq ft')}
            </p>
          </>
        )}
      </div>

      {result && (
        <>
          <div className="mt-4 grid gap-4 border-t border-ink-200 pt-4 sm:grid-cols-2">
            <div>
              <p className="text-xs font-semibold uppercase tracking-wide text-ink-600">
                {t('How this range is calculated')}
              </p>
              <dl className="mt-2 space-y-1.5 text-sm">
                <div className="flex items-start justify-between gap-3">
                  <dt className="text-ink-600">{t('Built-up area')}</dt>
                  <dd className="text-right font-medium text-ink-800">
                    {formatNumber(result.perFloorSqFt)} × {result.floors} = {formatNumber(result.totalSqFt)} {t('sq ft')}
                  </dd>
                </div>
                <div className="flex items-start justify-between gap-3">
                  <dt className="text-ink-600">{t('Rate band')}</dt>
                  <dd className="text-right font-medium text-ink-800">
                    ₹{formatNumber(result.rateLow)}–₹{formatNumber(result.rateHigh)} / {t('sq ft')}
                  </dd>
                </div>
                <div className="flex items-start justify-between gap-3">
                  <dt className="text-ink-600">{t('Finish quality')}</dt>
                  <dd className="text-right font-medium text-ink-800">{t(QUALITY_LABEL[result.quality])}</dd>
                </div>
              </dl>
              <p className="mt-2.5 text-xs leading-5 text-ink-600">
                {t('Rates are broad Indian residential planning bands; actual quotes vary by city, design, soil and material prices.')}
              </p>
            </div>

            <div>
              <p className="text-xs font-semibold uppercase tracking-wide text-ink-600">
                {t('Material estimate (rough)')}
              </p>
              <div className="mt-2 grid grid-cols-2 gap-2">
                <MaterialStat label={t('Cement')} value={`${formatNumber(result.materials.cementBags)} ${t('bags')}`} />
                <MaterialStat label={t('Steel')} value={`${formatNumber(result.materials.steelKg)} ${t('kg')}`} />
                <MaterialStat label={t('Sand')} value={`${formatNumber(result.materials.sandCft)} ${t('cft')}`} />
                <MaterialStat label={t('Aggregate')} value={`${formatNumber(result.materials.aggregateCft)} ${t('cft')}`} />
              </div>
            </div>
          </div>

          <div className="mt-4 space-y-1.5 text-xs leading-5 text-ink-600">
            <p>
              <span className="font-semibold text-ink-800">{t('Not included')}:</span>{' '}
              {t('Land cost, government approvals, boundary wall, interiors, landscaping and site development.')}
            </p>
            <p>
              {t('Rough planning range only — confirm the final budget with a qualified contractor or engineer before committing.')}
            </p>
          </div>
        </>
      )}

      {(onUseRate || action) && (
        <div className="mt-4 flex flex-col gap-3 sm:flex-row sm:items-center">
          {onUseRate && result && (
            <button
              type="button"
              onClick={() => onUseRate(result.suggestedRate)}
              className="inline-flex items-center justify-center gap-2 rounded-xl bg-brand-600 px-4 py-2.5 text-sm font-semibold text-white shadow-sm transition-colors hover:bg-brand-700 focus:outline-none focus-visible:ring-2 focus-visible:ring-brand-400 focus-visible:ring-offset-2"
            >
              {t('Use this rate')} · ₹{formatNumber(result.suggestedRate)}/{t('sq ft')}
            </button>
          )}
          {action}
        </div>
      )}
      {onUseRate && result && (
        <p className="mt-2 text-xs text-ink-600">
          {t('Uses the midpoint of the selected quality band; you can edit the rate after applying it.')}
        </p>
      )}
    </div>
  )
}
