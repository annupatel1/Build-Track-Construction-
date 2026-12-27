import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import {
  BadgeCheck, Briefcase, Check, MapPin, MessageCircle, Search, Users, X,
} from 'lucide-react'
import api, { errorMessage } from '../lib/api'
import { useT } from '../i18n/LanguageContext'
import { LABELS, options } from '../lib/labels'
import { formatINR, initials } from '../lib/format'
import CallButton from './Contact'
import {
  Badge, Button, Card, EmptyState, ErrorState, Input, PageLoader, Select,
} from './ui'

const EMPTY_FILTERS = {
  q: '', city: '', service: '', minExperience: '', maxRate: '', available: '', verified: '', sort: '',
}

export const whatsappHref = (phone, text) =>
  `https://wa.me/91${phone}?text=${encodeURIComponent(text || 'Hello, I found your profile on BuildTrack and would like to discuss construction work.')}`

/** Rich contractor directory with filters; optionally selectable for requirement invites. */
export default function ContractorBrowser({
  selectable = false,
  selected = new Set(),
  onToggle = () => {},
  initialCity = '',
  showStartProject = true,
}) {
  const { t } = useT()
  const [filters, setFilters] = useState({ ...EMPTY_FILTERS, city: initialCity || '' })
  const [list, setList] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [reloadKey, setReloadKey] = useState(0)

  const set = (key) => (e) => setFilters((f) => ({ ...f, [key]: e.target.value }))

  const hasFilters = Object.values(filters).some((v) => String(v).trim() !== '')

  useEffect(() => {
    const id = setTimeout(() => {
      setLoading(true)
      setError('')
      const params = {}
      Object.entries(filters).forEach(([key, value]) => {
        const cleaned = String(value || '').trim()
        if (cleaned) params[key] = cleaned
      })
      api.get('/api/directory/contractors', { params })
        .then(({ data }) => setList(data))
        .catch((err) => setError(errorMessage(err)))
        .finally(() => setLoading(false))
    }, 300)
    return () => clearTimeout(id)
  }, [filters, reloadKey])

  return (
    <div className="space-y-4">
      <Card className="p-4">
        <div className="relative mb-3">
          <Search className="pointer-events-none absolute left-3 top-3 h-4 w-4 text-ink-400" />
          <input value={filters.q} onChange={set('q')}
            placeholder={t('Search by name, city, area or work type')}
            className="h-10 w-full rounded-xl border border-field bg-white pl-9 pr-3 text-sm focus:outline-none focus:ring-2 focus:ring-brand-400" />
        </div>
        <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
          <Input label={t('City')} value={filters.city} onChange={set('city')} placeholder="Indore" />
          <Select label={t('Work type')} value={filters.service} onChange={set('service')}>
            <option value="">{t('Any work type')}</option>
            {options('contractorService').map((key) => (
              <option key={key} value={key}>{t(LABELS.contractorService[key])}</option>
            ))}
          </Select>
          <Select label={t('Sort by')} value={filters.sort} onChange={set('sort')}>
            <option value="">{t('Recommended')}</option>
            <option value="experience">{t('Most experience')}</option>
            <option value="rate_low">{t('Lowest rate first')}</option>
            <option value="rate_high">{t('Highest rate first')}</option>
            <option value="verified">{t('Verified first')}</option>
          </Select>
          <Input label={t('Minimum experience (years)')} type="number" min="0" max="70"
            value={filters.minExperience} onChange={set('minExperience')} placeholder="e.g. 5" />
          <Input label={t('Maximum rate (₹ / sq ft)')} type="number" min="0" step="any"
            value={filters.maxRate} onChange={set('maxRate')} placeholder="e.g. 1800" />
          <div className="grid grid-cols-2 gap-3">
            <Select label={t('Availability')} value={filters.available} onChange={set('available')}>
              <option value="">{t('Any')}</option>
              <option value="true">{t('Available now')}</option>
            </Select>
            <Select label={t('Verification')} value={filters.verified} onChange={set('verified')}>
              <option value="">{t('Any')}</option>
              <option value="true">{t('Verified only')}</option>
            </Select>
          </div>
        </div>
        {hasFilters && (
          <div className="mt-3 flex justify-end">
            <Button size="sm" variant="ghost" onClick={() => setFilters({ ...EMPTY_FILTERS })}>
              <X className="h-4 w-4" /> {t('Clear filters')}
            </Button>
          </div>
        )}
      </Card>

      {error ? <ErrorState message={error} onRetry={() => setReloadKey((k) => k + 1)} />
        : (loading && !list) ? <PageLoader />
          : !list || list.length === 0 ? (
            <EmptyState icon={Users} title={t('No contractors found')}
              text={hasFilters ? t('Try removing a filter or search in a nearby city.') : t('No contractors have registered in this area yet.')} />
          ) : (
            <>
              <p className="text-sm text-ink-500">
                {t('{n} contractors found', { n: list.length })}
                {loading ? ` · ${t('Updating...')}` : ''}
              </p>
              <div className="grid gap-3 md:grid-cols-2 xl:grid-cols-3">
                {list.map((c) => (
                  <ContractorCard key={c.id} contractor={c} selectable={selectable}
                    selected={selected.has(c.id)} onToggle={() => onToggle(c.id)}
                    showStartProject={showStartProject} />
                ))}
              </div>
            </>
          )}
    </div>
  )
}

function ContractorCard({ contractor: c, selectable, selected, onToggle, showStartProject }) {
  const { t } = useT()
  const services = c.services || []
  return (
    <Card className={`flex h-full flex-col p-4 ${selected ? 'ring-2 ring-brand-500' : ''}`}>
      <div className="flex items-start gap-3">
        <span className="flex h-11 w-11 shrink-0 items-center justify-center rounded-full bg-brand-50 font-semibold text-brand-700">
          {initials(c.name)}
        </span>
        <div className="min-w-0 flex-1">
          <p className="flex items-center gap-1.5 truncate font-semibold text-ink-900">
            {c.name}
            {c.verified && <BadgeCheck className="h-4 w-4 shrink-0 text-emerald-600" aria-label={t('Verified')} />}
          </p>
          <p className="mt-0.5 flex items-center gap-1 truncate text-xs text-ink-500">
            <MapPin className="h-3.5 w-3.5 shrink-0" />
            {[c.area, c.city].filter(Boolean).join(', ') || c.address || '-'}
          </p>
        </div>
        {selectable && (
          <button type="button" onClick={onToggle}
            className={`inline-flex shrink-0 items-center gap-1 rounded-lg border px-2.5 py-1.5 text-xs font-medium ${
              selected ? 'border-brand-500 bg-brand-50 text-brand-700' : 'border-field bg-white text-ink-600 hover:bg-ink-50'
            }`}>
            {selected && <Check className="h-3.5 w-3.5" />}
            {selected ? t('Selected') : t('Select')}
          </button>
        )}
      </div>

      <div className="mt-3 flex flex-wrap gap-1.5">
        <Badge tone={c.available ? 'success' : 'neutral'}>
          {c.available ? t('Available') : t('Not available')}
        </Badge>
        <Badge tone="neutral"><Briefcase className="mr-1 h-3 w-3" /> {c.experienceYears}+ {t('yrs')}</Badge>
        {c.ratePerSqFt > 0 && <Badge tone="brand">{formatINR(c.ratePerSqFt)} / {t('sq ft')}</Badge>}
      </div>

      {services.length > 0 ? (
        <div className="mt-2.5 flex flex-wrap gap-1.5">
          {services.map((s) => (
            <span key={s} className="rounded-md bg-ink-100 px-2 py-0.5 text-[11px] font-medium text-ink-700">
              {t(LABELS.contractorService[s] || s)}
            </span>
          ))}
        </div>
      ) : (
        <p className="mt-2 text-xs text-amber-700">{t('Profile incomplete — call to confirm work types and rate.')}</p>
      )}

      {c.bio && <p className="mt-3 line-clamp-3 text-sm leading-5 text-ink-600">{c.bio}</p>}

      {(c.teamSize > 0 || c.completedProjects > 0) && (
        <p className="mt-2 flex flex-wrap gap-x-3 gap-y-1 text-xs text-ink-500">
          {c.teamSize > 0 && <span>{c.teamSize} {t('workers in team')}</span>}
          {c.completedProjects > 0 && <span>{c.completedProjects} {t('projects completed')}</span>}
        </p>
      )}

      <div className="mt-auto flex flex-wrap items-center gap-2 border-t border-ink-100 pt-3">
        <div className="mt-3 flex w-full flex-wrap items-center gap-2">
          <CallButton phone={c.phone} label={t('Call')} />
          <a href={whatsappHref(c.phone)} target="_blank" rel="noreferrer"
            className="inline-flex h-9 items-center gap-1.5 rounded-lg border border-emerald-200 bg-emerald-50 px-3 text-sm font-medium text-emerald-800 hover:bg-emerald-100">
            <MessageCircle className="h-4 w-4" /> {t('WhatsApp')}
          </a>
          {!selectable && showStartProject && (
            <Link to={`/projects/new?contractor=${c.id}`} className="ml-auto">
              <Button size="sm">{t('Start project')}</Button>
            </Link>
          )}
        </div>
      </div>
    </Card>
  )
}
