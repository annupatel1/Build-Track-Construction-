import { useEffect, useState } from 'react'
import {
  CalendarDays, ClipboardList, MapPin, MessageCircle, Ruler, Send,
} from 'lucide-react'
import api, { errorMessage } from '../../lib/api'
import { useToast } from '../../context/ToastContext'
import { useT } from '../../i18n/LanguageContext'
import { LABELS } from '../../lib/labels'
import { formatDate, formatDateTime, formatINR, formatNumber } from '../../lib/format'
import CallButton from '../../components/Contact'
import { whatsappHref } from '../../components/ContractorBrowser'
import StatusBadge from '../../components/Status'
import {
  Alert, Badge, Button, Card, EmptyState, ErrorState, Input, PageHeader, PageLoader, Textarea,
} from '../../components/ui'

export default function QuoteRequests() {
  const { t } = useT()
  const [list, setList] = useState(null)
  const [error, setError] = useState('')
  const [reloadKey, setReloadKey] = useState(0)

  useEffect(() => {
    let alive = true
    setError('')
    api.get('/api/quotes/inbox')
      .then(({ data }) => { if (alive) setList(data) })
      .catch((err) => { if (alive) setError(errorMessage(err)) })
    return () => { alive = false }
  }, [reloadKey])

  const updateQuote = (updated) => {
    setList((items) => (items || []).map((q) => (q.id === updated.id ? updated : q)))
  }

  return (
    <>
      <PageHeader
        title={t('Quote requests')}
        subtitle={t('Owners can send you their requirement. Send a quote or decline politely.')}
        backTo="/"
      />
      {error ? <ErrorState message={error} onRetry={() => setReloadKey((k) => k + 1)} />
        : !list ? <PageLoader />
          : list.length === 0 ? (
            <EmptyState icon={ClipboardList} title={t('No quote requests yet')}
              text={t('Complete your contractor profile so owners can find you and send requirements.')} />
          ) : (
            <div className="space-y-4">
              {list.map((quote) => <QuoteCard key={quote.id} quote={quote} onUpdated={updateQuote} />)}
            </div>
          )}
    </>
  )
}

function QuoteCard({ quote, onUpdated }) {
  const { t } = useT()
  const toast = useToast()
  const r = quote.requirement
  const [editing, setEditing] = useState(quote.status === 'REQUESTED')
  const [amount, setAmount] = useState(quote.amount ?? '')
  const [days, setDays] = useState(quote.durationDays ?? '')
  const [note, setNote] = useState(quote.responseNote || '')
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  const respond = async () => {
    setError('')
    const numericAmount = Number(amount)
    const numericDays = Number(days)
    if (!numericAmount || numericAmount <= 0) return setError(t('Enter a valid quote amount'))
    if (!numericDays || numericDays < 1) return setError(t('Enter a valid duration in days'))
    setBusy(true)
    try {
      const { data } = await api.post(`/api/quotes/${quote.id}/respond`, {
        amount: numericAmount,
        durationDays: numericDays,
        note: note.trim() || null,
      })
      onUpdated(data)
      setEditing(false)
      toast.success(t('Quote sent'))
    } catch (err) {
      setError(errorMessage(err))
    } finally {
      setBusy(false)
    }
  }

  const decline = async () => {
    if (!window.confirm(t('Decline this request?'))) return
    setError('')
    setBusy(true)
    try {
      const { data } = await api.post(`/api/quotes/${quote.id}/decline`, { note: note.trim() || null })
      onUpdated(data)
      setEditing(false)
      toast.success(t('Request declined'))
    } catch (err) {
      setError(errorMessage(err))
    } finally {
      setBusy(false)
    }
  }

  const active = quote.status === 'REQUESTED' || quote.status === 'QUOTED'
  const canDecline = active && r.status === 'OPEN'

  return (
    <Card className="p-4">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div className="min-w-0">
          <h2 className="flex items-center gap-1.5 font-semibold text-ink-900">
            <MapPin className="h-4 w-4 text-brand-600" /> {r.area}, {r.city} - {r.pincode}
          </h2>
          <p className="mt-1 text-xs text-ink-500">
            {t('Posted by')} {r.houseOwner?.name} · {formatDateTime(quote.createdAt)}
          </p>
        </div>
        <div className="flex flex-wrap gap-1.5">
          <StatusBadge group="quoteStatus" value={quote.status} />
          <StatusBadge group="requirementStatus" value={r.status} />
        </div>
      </div>

      <div className="mt-2 flex flex-wrap gap-2">
        <Badge tone="neutral"><Ruler className="mr-1 h-3 w-3" /> {formatNumber(r.areaSqFt)} sq ft</Badge>
        <Badge tone="brand">{t(LABELS.contractType[r.contractType])}</Badge>
        <Badge tone="neutral"><CalendarDays className="mr-1 h-3 w-3" /> {formatDate(r.postedDate)}</Badge>
      </div>

      {r.description && <p className="mt-3 text-sm text-ink-600">{r.description}</p>}
      {quote.message && (
        <p className="mt-3 rounded-xl bg-ink-50 px-3 py-2 text-sm text-ink-700">
          <b>{t('Owner message')}:</b> {quote.message}
        </p>
      )}

      {quote.status === 'QUOTED' && !editing && (
        <div className="mt-4 grid grid-cols-2 gap-2 rounded-xl bg-brand-50 p-4">
          <div>
            <p className="text-xs text-ink-500">{t('Your quote')}</p>
            <p className="font-semibold text-ink-900">{formatINR(quote.amount)}</p>
          </div>
          <div>
            <p className="text-xs text-ink-500">{t('Duration')}</p>
            <p className="font-semibold text-ink-900">{quote.durationDays} {t('days')}</p>
          </div>
          {quote.responseNote && <p className="col-span-2 text-sm text-ink-700"><b>{t('Your note')}:</b> {quote.responseNote}</p>}
        </div>
      )}

      {!editing && active && r.status === 'OPEN' && (
        <div className="mt-4 flex flex-wrap gap-2">
          <Button variant="secondary" onClick={() => setEditing(true)}>{t('Revise quote')}</Button>
          {canDecline && <Button variant="ghost" onClick={decline} loading={busy}>{t('Decline')}</Button>}
        </div>
      )}

      {editing && r.status === 'OPEN' && (
        <div className="mt-4 space-y-3 rounded-xl border border-field p-4">
          {error && <Alert>{error}</Alert>}
          <div className="grid gap-3 sm:grid-cols-2">
            <Input label={t('Quote amount (₹)')} type="number" inputMode="decimal" min="1" step="any"
              value={amount} onChange={(e) => setAmount(e.target.value)} required />
            <Input label={t('Duration (days)')} type="number" inputMode="numeric" min="1" step="1"
              value={days} onChange={(e) => setDays(e.target.value)} required />
          </div>
          <Textarea label={t('Note for owner (optional)')} rows={2} value={note}
            onChange={(e) => setNote(e.target.value)}
            placeholder={t('What is included, material scope, timeline, etc.')} />
          <div className="flex flex-wrap gap-2">
            <Button onClick={respond} loading={busy}>
              <Send className="h-4 w-4" /> {t('Send quote')}
            </Button>
            {quote.status === 'QUOTED' && (
              <Button variant="secondary" onClick={() => setEditing(false)} disabled={busy}>{t('Cancel')}</Button>
            )}
            {canDecline && (
              <Button variant="ghost" onClick={decline} loading={busy}>{t('Decline')}</Button>
            )}
          </div>
        </div>
      )}

      {r.status !== 'OPEN' && (
        <p className="mt-3 text-sm text-ink-500">{t('This requirement is closed.')}</p>
      )}

      <div className="mt-4 flex flex-wrap items-center gap-2 border-t border-ink-100 pt-3">
        <CallButton phone={r.houseOwner?.phone} label={t('Call owner')} />
        {r.houseOwner?.phone && (
          <a href={whatsappHref(r.houseOwner.phone, `Hello ${r.houseOwner.name}, I am ${quote.contractor?.name} and received your requirement on BuildTrack.`)}
            target="_blank" rel="noreferrer"
            className="inline-flex h-9 items-center gap-1.5 rounded-lg border border-emerald-200 bg-emerald-50 px-3 text-sm font-medium text-emerald-800 hover:bg-emerald-100">
            <MessageCircle className="h-4 w-4" /> {t('WhatsApp')}
          </a>
        )}
        {quote.respondedAt && (
          <span className="ml-auto text-xs text-ink-500">
            {t('Updated')} {formatDateTime(quote.respondedAt)}
          </span>
        )}
      </div>
    </Card>
  )
}
