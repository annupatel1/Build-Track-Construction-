import { useEffect, useState } from 'react'
import { Link, useParams, useSearchParams } from 'react-router-dom'
import { ArrowLeft, Banknote, HardHat, MapPin, PencilRuler, Receipt, TrendingUp, Trash2, UserCheck, UserPlus, Wallet } from 'lucide-react'
import api, { errorMessage } from '../../lib/api'
import useFetch from '../../hooks/useFetch'
import { useAuth } from '../../context/AuthContext'
import { useToast } from '../../context/ToastContext'
import { useT } from '../../i18n/LanguageContext'
import { LABELS, options } from '../../lib/labels'
import { formatDate, formatINR, formatNumber } from '../../lib/format'
import { projectFinance, wageSummary } from '../../lib/calc'
import CallButton from '../../components/Contact'
import StatusBadge from '../../components/Status'
import { Alert, Button, Card, ErrorState, Input, Modal, PageLoader, Progress, Row, StatCard, Tabs } from '../../components/ui'
import { ExpensesTab, LabourTab, PaymentsTab } from './ProjectTabs'
import { MaterialsTab } from './ProjectMaterialsTab'
import { IssuesTab, MilestonesTab, ProgressTab, SiteSnapshot, TasksTab } from './ProjectSiteTabs'
import ProjectAttendanceTab from './ProjectAttendanceTab'

const get = (url) => api.get(url).then((r) => r.data)

export default function ProjectDetail() {
  const { id } = useParams()
  const { user } = useAuth()
  const { t } = useT()
  const toast = useToast()
  const role = user.roleName
  const canViewSite = ['HOUSE_OWNER', 'CONTRACTOR', 'ENGINEER', 'SUPERVISOR', 'ADMIN'].includes(role)
  const canViewFinance = ['HOUSE_OWNER', 'CONTRACTOR', 'ADMIN'].includes(role)
  const canViewEngineers = canViewFinance
  const canManageSupervisors = ['HOUSE_OWNER', 'CONTRACTOR', 'ADMIN'].includes(role)
  const canInviteEngineers = role === 'HOUSE_OWNER' || role === 'CONTRACTOR'
  const isEngineer = role === 'ENGINEER'
  const isSupervisor = role === 'SUPERVISOR'
  const [params] = useSearchParams()
  const [tab, setTab] = useState(params.get('tab') || 'overview')
  const [supervisorOpen, setSupervisorOpen] = useState(false)

  const { data, loading, error, reload } = useFetch(async () => {
    const project = await get(`/api/projects/${id}`)
    if (!canViewSite) return { project }

    const [progressReports, tasks, milestones, issues, stockLedger, materialRequests, supervisors] = await Promise.all([
      get(`/api/projects/${id}/progress-reports`),
      get(`/api/projects/${id}/tasks`),
      get(`/api/projects/${id}/milestones`),
      get(`/api/projects/${id}/issues`),
      get(`/api/projects/${id}/stock-ledger`),
      get(`/api/projects/${id}/material-requests`),
      get(`/api/projects/${id}/supervisors`).catch(() => []),
    ])

    if (!canViewFinance) {
      return {
        project, progressReports, tasks, milestones, issues, stockLedger, materialRequests, supervisors,
      }
    }

    const [payments, expenses, assignments, engineers, suppliers, purchaseOrders] = await Promise.all([
      get(`/api/payments/project/${id}`),
      get(`/api/expenses/project/${id}`),
      get(`/api/assignments/project/${id}`),
      canViewEngineers ? get(`/api/projects/${id}/engineers`) : Promise.resolve([]),
      get(`/api/projects/${id}/suppliers`),
      get(`/api/projects/${id}/purchase-orders`),
    ])
    // wage figures are only visible to the contractor (house owners may not see wages)
    let wages = []
    if (role === 'CONTRACTOR' || role === 'ADMIN') {
      wages = await Promise.all(assignments.map(async (a) => {
        const [att, lp] = await Promise.all([get(`/api/attendance/assignment/${a.id}`), get(`/api/labour-payments/assignment/${a.id}`)])
        return wageSummary(a, att, lp)
      }))
    }
    return {
      project, progressReports, tasks, milestones, issues, stockLedger, materialRequests,
      payments, expenses, assignments, wages, engineers, supervisors, suppliers, purchaseOrders,
    }
  }, [id, role, canViewSite, canViewFinance, canViewEngineers])

  if (loading) return <PageLoader />
  if (error) return <ErrorState message={error} onRetry={reload} />

  const {
    project, progressReports = [], tasks = [], milestones = [], issues = [],
    stockLedger = null, materialRequests = [], suppliers = [], purchaseOrders = [],
    payments = [], expenses = [], assignments = [], wages = [], engineers = [], supervisors = [],
  } = data
  const fin = projectFinance(project, payments, expenses, wages)
  const canManageStatus = role === 'HOUSE_OWNER' || role === 'CONTRACTOR'
  const isContractor = role === 'CONTRACTOR'
  const openTasks = tasks.filter((task) => task.status !== 'DONE').length
  const openIssues = issues.filter((issue) => issue.status !== 'RESOLVED').length
  const materials = stockLedger?.materials || []
  const lowStockCount = stockLedger?.lowStockCount || 0

  const changeStatus = async (status) => {
    try {
      await api.patch(`/api/projects/${id}/status`, { status })
      toast.success(t('Status updated'))
      reload()
    } catch (err) { toast.error(errorMessage(err)) }
  }

  const tabs = [{ id: 'overview', label: t('Overview') }]
  if (canViewSite) {
    tabs.push({ id: 'attendance', label: t('Attendance') })
  }
  if (canViewSite) {
    tabs.push(
      { id: 'progress', label: `${t('Progress')} (${progressReports.length})` },
      { id: 'tasks', label: `${t('Tasks')} (${openTasks})` },
      { id: 'milestones', label: `${t('Milestones')} (${milestones.length})` },
      { id: 'issues', label: `${t('Issues')} (${openIssues})` },
      { id: 'materials', label: `${t('Materials')} (${materials.length})` },
    )
  }
  if (canViewFinance) {
    tabs.push(
      { id: 'labour', label: `${t('Labour')} (${assignments.length})` },
      { id: 'expenses', label: t('Expenses') },
      { id: 'payments', label: t('Payments') },
    )
  }

  const removeSupervisor = async (member) => {
    if (!window.confirm(t('Remove {name} as supervisor?', { name: member.name }))) return
    try {
      await api.delete(`/api/projects/${id}/supervisors/${member.membershipId}`)
      toast.success(t('Supervisor removed'))
      reload()
    } catch (err) { toast.error(errorMessage(err)) }
  }

  const removeEngineer = async (member) => {
    if (!window.confirm(t('Remove {name} from this project?', { name: member.name }))) return
    try {
      await api.delete(`/api/projects/${id}/engineers/${member.membershipId}`)
      toast.success(t('Engineer removed'))
      reload()
    } catch (err) { toast.error(errorMessage(err)) }
  }

  return (
    <>
      <Link to="/projects" className="mb-3 inline-flex items-center gap-1 text-sm text-ink-500 hover:text-ink-800">
        <ArrowLeft className="h-4 w-4" /> {t('Projects')}
      </Link>

      <div className="mb-5 flex flex-wrap items-start justify-between gap-3">
        <div className="min-w-0">
          <h1 className="text-xl font-semibold text-ink-900 sm:text-2xl">{project.title}</h1>
          <p className="mt-1 flex items-center gap-1.5 text-sm text-ink-500"><MapPin className="h-4 w-4" /> {project.location}</p>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          {canInviteEngineers && (
            <Link to="/engineers"><Button size="sm" variant="secondary"><UserPlus className="h-4 w-4" /> {t('Find engineer')}</Button></Link>
          )}
          {canManageStatus ? (
            <select value={project.status} onChange={(e) => changeStatus(e.target.value)}
              className="h-10 rounded-xl border border-field bg-white px-3 text-sm font-medium focus:outline-none focus:ring-2 focus:ring-brand-400">
              {options('projectStatus').map((s) => <option key={s} value={s}>{t(LABELS.projectStatus[s])}</option>)}
            </select>
          ) : <StatusBadge group="projectStatus" value={project.status} />}
        </div>
      </div>

      <Tabs tabs={tabs} value={tab} onChange={setTab} />

      {tab === 'overview' && (
        <div className="space-y-5">
          {canViewSite && lowStockCount > 0 && (
            <Alert tone="warning">
              {t('{n} materials are below their minimum stock level.', { n: lowStockCount })}
            </Alert>
          )}
          {canViewSite && (
            <SiteSnapshot reports={progressReports} tasks={tasks} milestones={milestones} issues={issues} />
          )}

          {canViewFinance && (
            <>
              <div className="grid grid-cols-2 gap-3 lg:grid-cols-4">
                <StatCard label={t('Estimated cost')} value={formatINR(fin.estimated)} icon={Banknote} tone="ink" />
                <StatCard label={t('Received from owner')} value={formatINR(fin.received)} icon={Wallet} tone="green" />
                <StatCard label={t('Balance due')} value={formatINR(fin.due)} icon={Receipt} tone="amber" />
                {isContractor
                  ? <StatCard label={t('Estimated profit')} value={formatINR(fin.profit)} icon={TrendingUp} tone={fin.profit >= 0 ? 'brand' : 'red'} />
                  : <StatCard label={t('Material expenses')} value={formatINR(fin.materials)} icon={Receipt} tone="brand" />}
              </div>
              <Card className="p-4">
                <div className="mb-2 flex justify-between text-sm">
                  <span className="text-ink-600">{t('Payment progress')}</span>
                  <span className="font-medium text-ink-900">{fin.estimated ? Math.round((fin.received / fin.estimated) * 100) : 0}%</span>
                </div>
                <Progress value={fin.estimated ? (fin.received / fin.estimated) * 100 : 0} />
              </Card>
              {isContractor && (
                <Alert tone="info">
                  {t('Profit = received from owner − wages earned')}
                  {project.contractType === 'LABOUR_MATERIAL' ? ` − ${t('material expenses')}` : ''}.{' '}
                  {t('Wages earned so far')}: <b>{formatINR(fin.wagesEarned)}</b>
                </Alert>
              )}
            </>
          )}

          <div className="grid gap-4 md:grid-cols-2">
            <Card className="p-4">
              <h3 className="mb-1 font-semibold text-ink-900">{t('Project details')}</h3>
              <div className="divide-y divide-ink-100">
                <Row label={t('Area')}>{formatNumber(project.areaSqFt)} sq ft</Row>
                {canViewFinance && <Row label={t('Rate')}>{formatINR(project.ratePerSqFt)} / sq ft</Row>}
                <Row label={t('Contract type')}>{t(LABELS.contractType[project.contractType])}</Row>
                <Row label={t('Start date')}>{formatDate(project.startDate)}</Row>
                <Row label={t('End date')}>{formatDate(project.endDate)}</Row>
              </div>
            </Card>
            <Card className="p-4">
              <h3 className="mb-1 font-semibold text-ink-900">{t('People')}</h3>
              <div className="divide-y divide-ink-100">
                {project.houseOwner
                  ? <Person label={t('House owner')} person={project.houseOwner} />
                  : <Row label={t('House owner')}>{t('Self-managed site')}</Row>}
                <Person label={t('Contractor')} person={project.contractor} />
              </div>
              {role === 'LABOUR' && <p className="mt-3 flex items-center gap-1.5 text-xs text-ink-500"><HardHat className="h-4 w-4" /> {t('You are working on this site')}</p>}
              {isEngineer && <p className="mt-3 flex items-center gap-1.5 text-xs text-ink-500"><PencilRuler className="h-4 w-4" /> {t('You are an engineer on this project')}</p>}
              {isSupervisor && <p className="mt-3 flex items-center gap-1.5 text-xs text-ink-500"><UserCheck className="h-4 w-4" /> {t('You are a supervisor on this project')}</p>}
            </Card>
          </div>


          {canViewSite && (
            <Card className="p-4">
              <div className="mb-2 flex flex-wrap items-center justify-between gap-2">
                <div>
                  <h3 className="font-semibold text-ink-900">{t('Site supervisors')} ({supervisors.length})</h3>
                  <p className="mt-0.5 text-xs text-ink-500">{t('Supervisors can mark day-to-day attendance for this site.')}</p>
                </div>
                {canManageSupervisors && (
                  <Button size="sm" variant="secondary" onClick={() => setSupervisorOpen(true)}>
                    <UserPlus className="h-4 w-4" /> {t('Add supervisor')}
                  </Button>
                )}
              </div>
              {supervisors.length === 0 ? (
                <p className="text-sm text-ink-500">{t('No supervisor assigned yet.')}</p>
              ) : (
                <div className="divide-y divide-ink-100">
                  {supervisors.map((member) => (
                    <div key={member.membershipId} className="flex flex-wrap items-center justify-between gap-2 py-2.5">
                      <div className="min-w-0">
                        <p className="truncate font-medium text-ink-900">{member.name}</p>
                        <p className="truncate text-xs text-ink-500">+91 {member.phone}</p>
                      </div>
                      <div className="flex items-center gap-2">
                        <CallButton phone={member.phone} label={t('Call')} />
                        {canManageSupervisors && (
                          <Button size="sm" variant="ghost" onClick={() => removeSupervisor(member)} aria-label={t('Remove supervisor')}>
                            <Trash2 className="h-4 w-4" />
                          </Button>
                        )}
                      </div>
                    </div>
                  ))}
                </div>
              )}
            </Card>
          )}

          {canViewEngineers && (
            <Card className="p-4">
              <div className="mb-2 flex flex-wrap items-center justify-between gap-2">
                <h3 className="font-semibold text-ink-900">{t('Project engineers')} ({engineers.length})</h3>
                <Link to="/engineers" className="text-sm font-medium text-brand-700 hover:underline">{t('Find engineer')} →</Link>
              </div>
              {engineers.length === 0 ? (
                <p className="text-sm text-ink-500">{t('No engineer has joined this project yet.')}</p>
              ) : (
                <div className="divide-y divide-ink-100">
                  {engineers.map((member) => (
                    <div key={member.membershipId} className="flex flex-wrap items-center justify-between gap-2 py-2.5">
                      <div className="min-w-0">
                        <p className="truncate font-medium text-ink-900">{member.name}</p>
                        <p className="truncate text-xs text-ink-500">
                          {member.specialty || t('Engineer')} · {member.experienceYears}+ {t('years')} · {member.city || '-'}
                        </p>
                      </div>
                      <div className="flex items-center gap-2">
                        <CallButton phone={member.phone} label={t('Call')} />
                        <Button size="sm" variant="ghost" onClick={() => removeEngineer(member)} aria-label={t('Remove engineer')}>
                          <Trash2 className="h-4 w-4" />
                        </Button>
                      </div>
                    </div>
                  ))}
                </div>
              )}
            </Card>
          )}

          {isEngineer && (
            <Alert tone="info">{t('Financial details are hidden. You can write progress reports, update tasks assigned to you, and raise or comment on site issues.')}</Alert>
          )}
          {isSupervisor && (
            <Alert tone="info">{t('Financial details are hidden. Open the Attendance tab to mark daily muster roll for the workers on this site.')}</Alert>
          )}
        </div>
      )}

      {tab === 'attendance' && canViewSite && (
        <ProjectAttendanceTab project={project} canMark={['CONTRACTOR', 'SUPERVISOR', 'ADMIN'].includes(role)} />
      )}
      {tab === 'progress' && canViewSite && (
        <ProgressTab project={project} reports={progressReports} role={role} onChange={reload} />
      )}
      {tab === 'tasks' && canViewSite && (
        <TasksTab project={project} tasks={tasks} milestones={milestones} engineers={engineers} role={role} onChange={reload} />
      )}
      {tab === 'milestones' && canViewSite && (
        <MilestonesTab project={project} milestones={milestones} role={role} onChange={reload} />
      )}
      {tab === 'issues' && canViewSite && (
        <IssuesTab project={project} issues={issues} engineers={engineers} role={role} onChange={reload} />
      )}
      {tab === 'materials' && canViewSite && (
        <MaterialsTab project={project} stockLedger={stockLedger} suppliers={suppliers}
          requests={materialRequests} orders={purchaseOrders} role={role} onChange={reload} />
      )}
      {tab === 'labour' && canViewFinance && <LabourTab project={project} assignments={assignments} role={role} onChange={reload} />}
      {tab === 'expenses' && canViewFinance && <ExpensesTab project={project} expenses={expenses} role={role} onChange={reload} />}
      {tab === 'payments' && canViewFinance && <PaymentsTab project={project} payments={payments} fin={fin} role={role} onChange={reload} />}

      <AddSupervisorModal open={supervisorOpen} onClose={() => setSupervisorOpen(false)} projectId={project.id}
        onDone={reload} />
    </>
  )
}


function AddSupervisorModal({ open, onClose, projectId, onDone }) {
  const { t } = useT()
  const toast = useToast()
  const [name, setName] = useState('')
  const [phone, setPhone] = useState('')
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    if (open) {
      setName('')
      setPhone('')
      setError('')
    }
  }, [open])

  const submit = async () => {
    setError('')
    const digits = phone.replace(/\D/g, '').slice(-10)
    if (!name.trim()) return setError(t('Supervisor name is required'))
    if (digits.length !== 10) return setError(t('Enter a valid 10-digit mobile number'))
    setBusy(true)
    try {
      await api.post(`/api/projects/${projectId}/supervisors`, { name: name.trim(), phone: digits })
      toast.success(t('Supervisor assigned'))
      onDone()
      onClose()
    } catch (err) {
      setError(errorMessage(err))
    } finally {
      setBusy(false)
    }
  }

  return (
    <Modal open={open} onClose={onClose} title={t('Assign site supervisor')}
      footer={(
        <>
          <Button variant="secondary" onClick={onClose}>{t('Cancel')}</Button>
          <Button onClick={submit} loading={busy}>{t('Assign supervisor')}</Button>
        </>
      )}>
      <div className="space-y-3">
        {error && <Alert>{error}</Alert>}
        <p className="text-sm text-ink-600">
          {t('The supervisor can log in with this mobile number and mark attendance only for projects assigned to them.')}
        </p>
        <Input label={t('Supervisor name')} value={name} onChange={(e) => setName(e.target.value)}
          placeholder="Ramesh Patel" autoFocus />
        <Input label={t('Mobile number')} value={phone} onChange={(e) => setPhone(e.target.value)}
          prefix="+91" inputMode="numeric" maxLength={14} placeholder="98765 43210" />
      </div>
    </Modal>
  )
}

function Person({ label, person }) {
  if (!person) return null
  return (
    <div className="flex items-center justify-between gap-3 py-2.5">
      <div className="min-w-0">
        <p className="text-xs text-ink-500">{label}</p>
        <p className="truncate font-medium text-ink-900">{person.name}</p>
      </div>
      <CallButton phone={person.phone} label="Call" />
    </div>
  )
}
