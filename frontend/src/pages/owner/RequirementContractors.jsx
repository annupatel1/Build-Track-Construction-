import { useEffect, useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import {
  CalendarDays, MapPin, MessageCircle, Ruler, Send, Trash2, Users,
} from 'lucide-react'
import api, { errorMessage } from '../../lib/api'
import { useToast } from '../../context/ToastContext'
import { useT } from '../../i18n/LanguageContext'
import { LABELS } from '../../lib/labels'
import { formatDate, formatINR, formatNumber } from '../../lib/format'
import CallButton from '../../components/Contact'
import ContractorBrowser, { whatsappHref } from '../../components/ContractorBrowser'
import StatusBadge from '../../components/Status'
import {
  Alert, Badge, Button, Card, EmptyState, ErrorState, PageHeader, PageLoader, SectionTitle, Textarea,
} from '../../components/ui'

export default function RequirementContractors() {
  const { id } = useParams()
  const { t } = useT()
  const toast = useToast()

  const [requirement, setRequirement] = useState(null)
  const [quotes, setQuotes] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [selected, setSelected] = useState(() => new Set())
  const [message, setMessage] = useState('')
  const [busy, setBusy] = useState(false)
  const [inviteError, setInviteError] = useState('')

  const loadQuotes = async () => {
    const { data } = await api.get(`/api/requirements/${id}/quotes`)
    setQuotes(data)
  }

  useEffect(() => {
    let alive = true
    Promise.all([
      api.get('/api/requirements/my'),
      api.get(`/api/requirements/${id}/quotes`),
    ]).then(([requirementsRes, quotesRes]) => {
      if (!alive) return
      const found = requirementsRes.data.find((r) => String(r.id) === String(id))
      if (!found) {
        setError('Requirement not found')
        return
      }
      setRequirement(found)
      setQuotes(quotesRes.data)
    }).catch((err) => {
      if (alive) setError(errorMessage(err))
    }).finally(() => {
      if (alive) setLoading(false)
    })
    return () => { alive = false }
  }, [id])

  const toggle = (contractorId) => {
    setSelected((prev) => {
      const next = new Set(prev)
      if (next.has(contractorId)) next.delete(contractorId)
      else next.add(contractorId)
      return next
    })
  }

  const invite = async () => {
    const ids = [...selected]
    if (!ids.length) return
    setInviteError('')
    setBusy(true)
    try {
      const { data } = await api.post(`/api/requirements/${id}/quotes`, {
        contractorIds: ids,
        message: message.trim() || null,
      })
      setQuotes(data)
      setSelected(new Set())
      setMessage('')
      toast.success(t('Requests sent to {n} contractors', { n: ids.length }))
    } catch (err) {
      setInviteError(errorMessage(err))
    } finally {
      setBusy(false)
    }
  }

  const withdraw = async (quote) => {
    if (!window.confirm(t('Withdraw this contractor request?'))) return
    try {
      await api.delete(`/api/requirements/${id}/quotes/${quote.id}`)
      await loadQuotes()
      toast.success(t('Request withdrawn'))
    } catch (err) {
      toast.error(errorMessage(err))
    }
  }

  if (loading) return <PageLoader />
  if (error) return <ErrorState message={error} />

  const quoted = quotes.filter((q) => q.status === 'QUOTED' && q.amount != null)
  const lowestAmount = quoted.length ? Math.min(...quoted.map((q) => Number(q.amount))) : null

  return (
    <>
      <PageHeader
        title={t('Find contractors for your requirement')}
        subtitle={t('Select contractors, send your requirement, and compare quotes side by side.')}
        backTo="/requirements"
      />

      {requirement && (
        <Card className="mb-6 p-4">
          <div className="flex flex-wrap items-start justify-between gap-3">
            <h2 className="flex items-center gap-1.5 font-semibold text-ink-900">
              <MapPin className="h-4 w-4 text-brand-600" />
              {requirement.area}, {requirement.city} - {requirement.pincode}
            </h2>
            <StatusBadge group="requirementStatus" value={requirement.status} />
          </div>
          <div className="mt-2 flex flex-wrap gap-2">
            <Badge tone="neutral"><Ruler className="mr-1 h-3 w-3" /> {formatNumber(requirement.areaSqFt)} sq ft</Badge>
            <Badge tone="brand">{t(LABELS.contractType[requirement.contractType])}</Badge>
            <Badge tone="neutral"><CalendarDays className="mr-1 h-3 w-3" /> {formatDate(requirement.postedDate)}</Badge>
          </div>
          {requirement.description && <p className="mt-3 text-sm text-ink-600">{requirement.description}</p>}
        </Card>
      )}

      <section className="space-y-3">
        <SectionTitle>{t('Choose contractors to request quotes')}</SectionTitle>
        {selected.size > 0 ? (
          <Card className="p-4">
            <div className="space-y-3">
              {inviteError && <Alert>{inviteError}</Alert>}
              <Textarea label={t('Message to selected contractors (optional)')} rows={2}
                value={message} onChange={(e) => setMessage(e.target.value)}
                placeholder={t('Share site visit timing, drawings or any specific instruction')} />
              <div className="flex flex-wrap items-center justify-between gap-3">
                <p className="text-sm text-ink-600">
                  {t('{n} contractors selected', { n: selected.size })}
                </p>
                <div className="flex gap-2">
                  <Button variant="secondary" onClick={() => setSelected(new Set())} disabled={busy}>
                    {t('Clear selection')}
                  </Button>
                  <Button onClick={invite} loading={busy}>
                    <Send className="h-4 w-4" /> {t('Send request to selected')}
                  </Button>
                </div>
              </div>
            </div>
          </Card>
        ) : (
          <p className="text-sm text-ink-500">{t('Select one or more contractors below, then send your requirement.')}</p>
        )}

        <ContractorBrowser selectable selected={selected} onToggle={toggle}
          initialCity={requirement?.city || ''} showStartProject={false} />
      </section>

      <section className="mt-8 space-y-3">
        <SectionTitle>{t('Requests and quotes')} ({quotes.length})</SectionTitle>
        {quotes.length === 0 ? (
          <EmptyState icon={Users} title={t('No requests sent yet')}
            text={t('Selected contractors will appear here with their quote amount and duration.')} />
        ) : (
          <div className="grid gap-3 md:grid-cols-2">
            {quotes.map((q) => {
              const isLowest = q.status === 'QUOTED' && quoted.length > 1
                && q.amount != null && Number(q.amount) === lowestAmount
              const canWithdraw = q.status === 'REQUESTED' || q.status === 'QUOTED'
              return (
                <Card key={q.id} className="flex flex-col p-4">
                  <div className="flex items-start justify-between gap-3">
                    <div className="min-w-0">
                      <p className="truncate font-semibold text-ink-900">{q.contractor?.name}</p>
                      <p className="truncate text-xs text-ink-500">
                        {[q.contractor?.area, q.contractor?.city].filter(Boolean).join(', ') || q.contractor?.phone}
                      </p>
                    </div>
                    <div className="flex shrink-0 flex-wrap justify-end gap-1.5">
                      <StatusBadge group="quoteStatus" value={q.status} />
                      {isLowest && <Badge tone="success">{t('Lowest quote')}</Badge>}
                    </div>
                  </div>

                  {q.status === 'QUOTED' && (
                    <div className="mt-3 grid grid-cols-2 gap-2 rounded-xl bg-brand-50 p-3">
                      <div>
                        <p className="text-xs text-ink-500">{t('Quote amount')}</p>
                        <p className="font-semibold text-ink-900">{formatINR(q.amount)}</p>
                      </div>
                      <div>
                        <p className="text-xs text-ink-500">{t('Duration')}</p>
                        <p className="font-semibold text-ink-900">{q.durationDays} {t('days')}</p>
                      </div>
                    </div>
                  )}

                  {q.message && (
                    <p className="mt-3 rounded-lg bg-ink-50 px-3 py-2 text-xs text-ink-600">
                      <b>{t('Your note')}:</b> {q.message}
                    </p>
                  )}
                  {q.responseNote && (
                    <p className="mt-2 rounded-lg bg-ink-50 px-3 py-2 text-xs text-ink-600">
                      <b>{t('Contractor note')}:</b> {q.responseNote}
                    </p>
                  )}

                  <div className="mt-auto flex flex-wrap items-center gap-2 border-t border-ink-100 pt-3">
                    <CallButton phone={q.contractor?.phone} label={t('Call')} />
                    {q.contractor?.phone && (
                      <a href={whatsappHref(q.contractor.phone, `Hello ${q.contractor.name}, regarding my requirement at ${requirement?.area}, ${requirement?.city}`)}
                        target="_blank" rel="noreferrer"
                        className="inline-flex h-9 items-center gap-1.5 rounded-lg border border-emerald-200 bg-emerald-50 px-3 text-sm font-medium text-emerald-800 hover:bg-emerald-100">
                        <MessageCircle className="h-4 w-4" /> {t('WhatsApp')}
                      </a>
                    )}
                    {q.status === 'QUOTED' && (
                      <Link to={`/projects/new?contractor=${q.contractor.id}`} className="ml-auto">
                        <Button size="sm">{t('Start project')}</Button>
                      </Link>
                    )}
                    {canWithdraw && (
                      <Button size="sm" variant="ghost" onClick={() => withdraw(q)}
                        aria-label={t('Withdraw request')} className={q.status === 'QUOTED' ? '' : 'ml-auto'}>
                        <Trash2 className="h-4 w-4" />
                      </Button>
                    )}
                  </div>
                </Card>
              )
            })}
          </div>
        )}
      </section>
    </>
  )
}
