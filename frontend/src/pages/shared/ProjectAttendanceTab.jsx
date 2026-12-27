import { useEffect, useMemo, useState } from 'react'
import { CalendarDays, CheckCheck, Copy, Save } from 'lucide-react'
import api, { errorMessage } from '../../lib/api'
import { useToast } from '../../context/ToastContext'
import { useT } from '../../i18n/LanguageContext'
import { LABELS, options } from '../../lib/labels'
import { formatDate, formatNumber, todayISO } from '../../lib/format'
import StatusBadge from '../../components/Status'
import { Alert, Badge, Button, Card, EmptyState, Input, PageLoader } from '../../components/ui'

const ATT_STYLE = {
  FULL_DAY: 'border-emerald-500 bg-emerald-50 text-emerald-800',
  HALF_DAY: 'border-amber-500 bg-amber-50 text-amber-800',
  OVERTIME: 'border-brand-500 bg-brand-50 text-brand-800',
  ABSENT: 'border-red-500 bg-red-50 text-red-800',
}

const addDays = (iso, days) => {
  const d = new Date(`${iso}T00:00:00`)
  d.setDate(d.getDate() + days)
  return d.toLocaleDateString('en-CA')
}

function draftFromRows(rows) {
  const next = {}
  for (const row of rows || []) {
    if (row.attendance) {
      next[row.assignmentId] = {
        status: row.attendance.status,
        overtimeHours: row.attendance.overtimeHours ?? 0,
      }
    }
  }
  return next
}

/** Project-level Daily Muster Roll: mark all active workers on one screen. */
export default function ProjectAttendanceTab({ project, canMark }) {
  const { t } = useT()
  const toast = useToast()
  const [date, setDate] = useState(todayISO())
  const [rows, setRows] = useState(null)
  const [draft, setDraft] = useState({})
  const [loading, setLoading] = useState(true)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [saveError, setSaveError] = useState('')

  const load = async (day) => {
    setLoading(true)
    setError('')
    try {
      const { data } = await api.get(`/api/projects/${project.id}/attendance`, { params: { date: day } })
      setRows(data)
      setDraft(draftFromRows(data))
    } catch (err) {
      setError(errorMessage(err))
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    load(date)
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [project.id, date])

  const counts = useMemo(() => {
    const c = { FULL_DAY: 0, HALF_DAY: 0, OVERTIME: 0, ABSENT: 0, UNSET: 0 }
    for (const row of rows || []) {
      const status = draft[row.assignmentId]?.status
      if (status) c[status] += 1
      else c.UNSET += 1
    }
    return c
  }, [rows, draft])

  const setStatus = (assignmentId, status) => {
    setDraft((prev) => ({
      ...prev,
      [assignmentId]: {
        status,
        overtimeHours: prev[assignmentId]?.overtimeHours || 0,
      },
    }))
  }

  const setOvertime = (assignmentId, value) => {
    setDraft((prev) => ({
      ...prev,
      [assignmentId]: {
        status: prev[assignmentId]?.status || 'OVERTIME',
        overtimeHours: value,
      },
    }))
  }

  const markAllPresent = () => {
    const next = {}
    for (const row of rows || []) {
      next[row.assignmentId] = {
        status: 'FULL_DAY',
        overtimeHours: draft[row.assignmentId]?.overtimeHours || 0,
      }
    }
    setDraft(next)
  }

  const copyYesterday = async () => {
    const previousDay = addDays(date, -1)
    setBusy(true)
    setSaveError('')
    try {
      const { data } = await api.get(`/api/projects/${project.id}/attendance`, { params: { date: previousDay } })
      const copied = draftFromRows(data)
      const count = Object.keys(copied).length
      if (count === 0) {
        toast.error(t('No attendance found for the previous day'))
        return
      }
      setDraft((prev) => ({ ...prev, ...copied }))
      toast.success(t('Copied attendance from {date}', { date: formatDate(previousDay) }))
    } catch (err) {
      toast.error(errorMessage(err))
    } finally {
      setBusy(false)
    }
  }

  const save = async () => {
    setSaveError('')
    const entries = (rows || [])
      .filter((row) => draft[row.assignmentId]?.status)
      .map((row) => {
        const entry = draft[row.assignmentId]
        return {
          assignmentId: row.assignmentId,
          status: entry.status,
          overtimeHours: entry.status === 'OVERTIME' ? Number(entry.overtimeHours || 0) : 0,
        }
      })
    if (entries.length === 0) {
      setSaveError(t('Mark at least one worker before saving'))
      return
    }
    setBusy(true)
    try {
      const { data } = await api.post(`/api/projects/${project.id}/attendance/bulk`, { date, entries })
      setRows(data)
      setDraft(draftFromRows(data))
      toast.success(t('Attendance saved'))
    } catch (err) {
      setSaveError(errorMessage(err))
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="space-y-4">
      <Card className="p-4">
        <div className="flex flex-wrap items-start justify-between gap-3">
          <div>
            <h2 className="flex items-center gap-2 font-semibold text-ink-900">
              <CalendarDays className="h-4 w-4 text-brand-600" /> {t('Daily muster roll')}
            </h2>
            <p className="mt-1 text-sm text-ink-500">
              {t('All active labour on this project. One device is enough — workers do not need a phone.')}
            </p>
          </div>
          <div className="w-full sm:w-44">
            <Input label={t('Attendance date')} type="date" max={todayISO()} value={date}
              onChange={(e) => setDate(e.target.value)} />
          </div>
        </div>

        {error && <Alert className="mt-4">{error}</Alert>}
        {saveError && <Alert className="mt-4">{saveError}</Alert>}

        {!loading && rows && rows.length > 0 && (
          <div className="mt-4 flex flex-wrap items-center gap-2">
            <Badge tone="success">{t('Present')}: {counts.FULL_DAY}</Badge>
            <Badge tone="warning">{t('Half day')}: {counts.HALF_DAY}</Badge>
            <Badge tone="brand">{t('Overtime')}: {counts.OVERTIME}</Badge>
            <Badge tone="danger">{t('Absent')}: {counts.ABSENT}</Badge>
            {counts.UNSET > 0 && <Badge tone="neutral">{t('Not marked')}: {counts.UNSET}</Badge>}
          </div>
        )}

        {canMark && rows && rows.length > 0 && (
          <div className="mt-4 flex flex-wrap gap-2 border-t border-ink-100 pt-4">
            <Button variant="secondary" onClick={markAllPresent} disabled={busy}>
              <CheckCheck className="h-4 w-4" /> {t('Mark all present')}
            </Button>
            <Button variant="secondary" onClick={copyYesterday} loading={busy}>
              <Copy className="h-4 w-4" /> {t('Copy yesterday')}
            </Button>
            <Button onClick={save} loading={busy}>
              <Save className="h-4 w-4" /> {t('Save attendance')}
            </Button>
          </div>
        )}
        {!canMark && (
          <p className="mt-4 border-t border-ink-100 pt-3 text-xs text-ink-500">
            {t('Only the contractor, assigned supervisor or admin can mark attendance.')}
          </p>
        )}
      </Card>

      {loading && !rows ? <PageLoader /> : !rows || rows.length === 0 ? (
        <EmptyState icon={CalendarDays} title={t('No active labour on this project')}
          text={t('Assign labour to the project to start the daily muster roll.')} />
      ) : (
        <Card className="divide-y divide-ink-100">
          {rows.map((row) => {
            const selected = draft[row.assignmentId]?.status
            const existing = row.attendance
            return (
              <div key={row.assignmentId} className="p-4">
                <div className="flex flex-wrap items-start justify-between gap-2">
                  <div className="min-w-0">
                    <p className="font-medium text-ink-900">{row.labour?.name}</p>
                    <p className="text-xs text-ink-500">
                      {t('Assigned')} {formatDate(row.assignedDate)}
                      {row.labour?.phone ? ` · +91 ${row.labour.phone}` : ''}
                    </p>
                  </div>
                  <div className="flex flex-wrap items-center gap-2">
                    {existing && <StatusBadge group="attendance" value={existing.status} />}
                    {existing?.markedByName && (
                      <span className="text-xs text-ink-500">{t('Marked by')} {existing.markedByName}</span>
                    )}
                  </div>
                </div>

                {canMark ? (
                  <>
                    <div className="mt-3 grid grid-cols-2 gap-2 sm:grid-cols-4">
                      {options('attendance').map((s) => (
                        <button key={s} type="button" onClick={() => setStatus(row.assignmentId, s)}
                          className={`h-10 rounded-xl border text-sm font-medium transition-colors ${
                            selected === s ? ATT_STYLE[s] : 'border-field bg-white text-ink-600 hover:bg-ink-50'
                          }`}>
                          {t(LABELS.attendance[s])}
                        </button>
                      ))}
                    </div>
                    {selected === 'OVERTIME' && (
                      <div className="mt-2 max-w-[180px]">
                        <Input label={t('Overtime hours')} type="number" inputMode="decimal" min="0" step="0.5"
                          value={draft[row.assignmentId]?.overtimeHours ?? ''}
                          onChange={(e) => setOvertime(row.assignmentId, e.target.value)} />
                      </div>
                    )}
                    {existing && selected && selected !== existing.status && (
                      <p className="mt-2 text-xs text-amber-700">{t('Changed — save attendance to update')}</p>
                    )}
                  </>
                ) : (
                  <p className="mt-2 text-sm text-ink-600">
                    {existing ? (
                      <>
                        {t(LABELS.attendance[existing.status])}
                        {existing.status === 'OVERTIME' ? ` (+${formatNumber(existing.overtimeHours)} ${t('hrs')})` : ''}
                      </>
                    ) : t('Not marked')}
                  </p>
                )}
              </div>
            )
          })}
        </Card>
      )}
    </div>
  )
}
