import { useEffect, useState } from 'react'
import { BadgeCheck, Briefcase, Check } from 'lucide-react'
import api, { errorMessage } from '../../lib/api'
import { useAuth } from '../../context/AuthContext'
import { useToast } from '../../context/ToastContext'
import { useT } from '../../i18n/LanguageContext'
import { LABELS, options } from '../../lib/labels'
import {
  Alert, Badge, Button, Card, Input, PageHeader, PageLoader, Select, Textarea,
} from '../../components/ui'

const EMPTY = {
  city: '', area: '', pincode: '', experienceYears: '', ratePerSqFt: '',
  bio: '', services: [], teamSize: '', completedProjects: '', available: true,
}

export default function ContractorProfile() {
  const { user } = useAuth()
  const { t } = useT()
  const toast = useToast()
  const [form, setForm] = useState(EMPTY)
  const [profile, setProfile] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  const set = (key) => (e) => setForm((f) => ({ ...f, [key]: e.target.value }))

  useEffect(() => {
    let alive = true
    api.get('/api/contractors/me')
      .then(({ data }) => {
        if (!alive) return
        setProfile(data)
        setForm({
          city: data.city || '',
          area: data.area || '',
          pincode: data.pincode || '',
          experienceYears: data.experienceYears ?? '',
          ratePerSqFt: data.ratePerSqFt ?? '',
          bio: data.bio || '',
          services: data.services || [],
          teamSize: data.teamSize ?? '',
          completedProjects: data.completedProjects ?? '',
          available: !!data.available,
        })
      })
      .catch((err) => {
        if (!alive) return
        if (err.response?.status !== 404) setError(errorMessage(err))
      })
      .finally(() => alive && setLoading(false))
    return () => { alive = false }
  }, [])

  const toggleService = (service) => {
    setForm((f) => ({
      ...f,
      services: f.services.includes(service)
        ? f.services.filter((s) => s !== service)
        : [...f.services, service],
    }))
  }

  const submit = async (e) => {
    e.preventDefault()
    setError('')
    if (form.services.length === 0) {
      setError(t('Choose at least one work type'))
      return
    }
    setBusy(true)
    try {
      const { data } = await api.put('/api/contractors/me', {
        city: form.city,
        area: form.area || null,
        pincode: form.pincode.trim() || null,
        experienceYears: Number(form.experienceYears || 0),
        ratePerSqFt: Number(form.ratePerSqFt || 0),
        bio: form.bio.trim() || null,
        services: form.services,
        teamSize: Number(form.teamSize || 0),
        completedProjects: Number(form.completedProjects || 0),
        available: !!form.available,
      })
      setProfile(data)
      setForm((f) => ({ ...f, services: data.services || [] }))
      toast.success(t('Contractor profile saved'))
    } catch (err) {
      setError(errorMessage(err))
    } finally {
      setBusy(false)
    }
  }

  if (loading) return <PageLoader />

  return (
    <>
      <PageHeader
        title={t('Contractor profile')}
        subtitle={t('This profile is shown to house owners when they search for contractors.')}
        backTo="/"
      />

      {!profile && (
        <Alert tone="info" className="mb-4">
          {t('Complete your profile so owners can find you by city, work type and budget.')}
        </Alert>
      )}

      <div className="grid gap-4 lg:grid-cols-[1.15fr_0.85fr]">
        <Card className="p-5">
          <form onSubmit={submit} className="space-y-4">
            {error && <Alert>{error}</Alert>}

            <div className="grid gap-3 sm:grid-cols-3">
              <Input label={t('City')} value={form.city} onChange={set('city')} placeholder="Indore" required />
              <Input label={t('Area')} value={form.area} onChange={set('area')} placeholder="Vijay Nagar" />
              <Input label={t('Pincode')} value={form.pincode} onChange={set('pincode')}
                inputMode="numeric" maxLength={6} placeholder="452010" />
            </div>

            <div className="grid gap-3 sm:grid-cols-2">
              <Input label={t('Experience (years)')} type="number" inputMode="numeric" min="0" max="70"
                value={form.experienceYears} onChange={set('experienceYears')} required />
              <Input label={t('Rate per sq ft (₹)')} type="number" inputMode="decimal" min="0" step="any"
                value={form.ratePerSqFt} onChange={set('ratePerSqFt')} required />
            </div>

            <div>
              <span className="mb-1.5 block text-sm font-medium text-ink-700">{t('Work types')}</span>
              <div className="grid grid-cols-2 gap-2 sm:grid-cols-3">
                {options('contractorService').map((service) => {
                  const active = form.services.includes(service)
                  return (
                    <button key={service} type="button" onClick={() => toggleService(service)}
                      className={`flex items-center justify-between gap-2 rounded-xl border px-3 py-2 text-left text-sm font-medium ${
                        active ? 'border-brand-500 bg-brand-50 text-brand-800' : 'border-field bg-white text-ink-600 hover:bg-ink-50'
                      }`}>
                      {t(LABELS.contractorService[service])}
                      {active && <Check className="h-4 w-4 shrink-0" />}
                    </button>
                  )
                })}
              </div>
            </div>

            <div className="grid gap-3 sm:grid-cols-2">
              <Input label={t('Team size')} type="number" inputMode="numeric" min="0"
                value={form.teamSize} onChange={set('teamSize')} placeholder="e.g. 12" />
              <Input label={t('Completed projects')} type="number" inputMode="numeric" min="0"
                value={form.completedProjects} onChange={set('completedProjects')} placeholder="e.g. 8" />
            </div>

            <Textarea label={t('About your work')} rows={4} value={form.bio} onChange={set('bio')}
              maxLength={255} placeholder={t('Describe your experience, team and type of projects you take')} />

            <Select label={t('Availability')} value={form.available ? 'true' : 'false'}
              onChange={(e) => setForm((f) => ({ ...f, available: e.target.value === 'true' }))}>
              <option value="true">{t('Available for new projects')}</option>
              <option value="false">{t('Not available right now')}</option>
            </Select>

            <Button type="submit" loading={busy} size="lg" className="w-full">
              <Briefcase className="h-4 w-4" /> {profile ? t('Save profile') : t('Create profile')}
            </Button>
          </form>
        </Card>

        <div className="space-y-4">
          <Card className="p-4">
            <h2 className="mb-2 flex items-center gap-2 font-semibold text-ink-900">
              <BadgeCheck className="h-4 w-4" /> {t('Profile status')}
            </h2>
            {profile ? (
              <div className="space-y-3 text-sm">
                <div className="flex items-center justify-between gap-3">
                  <span className="text-ink-500">{t('Completeness')}</span>
                  <Badge tone={profile.profileComplete ? 'success' : 'warning'}>
                    {profile.profileComplete ? t('Complete') : t('Incomplete')}
                  </Badge>
                </div>
                <div className="flex items-center justify-between gap-3">
                  <span className="text-ink-500">{t('Verification')}</span>
                  <Badge tone={profile.verified ? 'success' : 'neutral'}>
                    {profile.verified ? t('Verified') : t('Not verified')}
                  </Badge>
                </div>
                <div className="flex items-center justify-between gap-3">
                  <span className="text-ink-500">{t('Availability')}</span>
                  <Badge tone={profile.available ? 'success' : 'neutral'}>
                    {profile.available ? t('Available') : t('Not available')}
                  </Badge>
                </div>
              </div>
            ) : <p className="text-sm text-ink-500">{t('Your profile is not created yet.')}</p>}
          </Card>

          <Card className="p-4">
            <h2 className="mb-2 font-semibold text-ink-900">{t('Why complete your profile?')}</h2>
            <p className="text-sm leading-6 text-ink-600">
              {t('Owners filter contractors by city, work type, experience and rate. A complete profile gets more quote requests.')}
            </p>
            <p className="mt-2 text-xs text-ink-500">{user.email || user.phone}</p>
          </Card>
        </div>
      </div>
    </>
  )
}
