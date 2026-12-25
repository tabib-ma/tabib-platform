import { useMemo, useState } from 'react';
import { Link } from 'react-router';
import {
  Add,
  CalendarMonth,
  Check,
  Close,
  DeleteOutline,
  Inbox,
  PlayCircleOutline,
  TaskAlt,
  VoiceChat,
  WatchLater,
} from '../../shared/ui/icons';
import { ApiError } from '../../shared/api';
import type { AppointmentView, ConsultationMode, DayOfWeek, Specialty, VerificationStatus, WeeklySlot } from '../../shared/api/types';
import { formatDateTime, formatShortDate, moroccoToIso } from '../../shared/lib';
import {
  Alert,
  Avatar,
  Badge,
  Button,
  Card,
  EmptyState,
  Field,
  Input,
  LoadError,
  Modal,
  PageHeader,
  Select,
  Spinner,
  StatusBadge,
  Textarea,
  useToast,
} from '../../shared/ui';
import { useAppointmentActions, useMyAppointments } from '../appointments/hooks';
import { useSpecialties } from '../doctors/hooks';
import { useAddAbsence, useMySchedule, useMyProfile, useRemoveAbsence, useReplaceSchedule, useUpdateProfile } from './hooks';

const DAYS: Array<{ code: DayOfWeek; label: string }> = [
  { code: 'MONDAY', label: 'Lundi' },
  { code: 'TUESDAY', label: 'Mardi' },
  { code: 'WEDNESDAY', label: 'Mercredi' },
  { code: 'THURSDAY', label: 'Jeudi' },
  { code: 'FRIDAY', label: 'Vendredi' },
  { code: 'SATURDAY', label: 'Samedi' },
  { code: 'SUNDAY', label: 'Dimanche' },
];

export function DoctorRequestsPage() {
  const { data, isLoading, isError } = useMyAppointments('PENDING');
  const pending = data?.content ?? [];
  if (isLoading) return <Spinner />;

  return (
    <div className="stack">
      <PageHeader title="Demandes de rendez-vous" subtitle="Acceptez ou refusez les demandes des patients." />
      {isError ? (
        <Alert variant="danger">Les demandes n'ont pas pu être chargées. Réessayez.</Alert>
      ) : null}
      {!data ? null : pending.length === 0 ? (
        <Card className="card-pad">
          <EmptyState icon={Inbox} title="Aucune demande en attente" hint="Les nouvelles demandes apparaîtront ici." />
        </Card>
      ) : (
        <div className="stack">{pending.map((a) => <RequestRow key={a.id} appointment={a} />)}</div>
      )}
    </div>
  );
}

function RequestRow({ appointment }: { appointment: AppointmentView }) {
  const actions = useAppointmentActions();
  const toast = useToast();
  const [rejectOpen, setRejectOpen] = useState(false);
  const [reason, setReason] = useState('');
  const [error, setError] = useState('');

  async function run(fn: () => Promise<unknown>, okMsg: string) {
    setError('');
    try {
      await fn();
      toast.push(okMsg, 'ok');
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Action impossible.');
    }
  }

  return (
    <Card className="card-pad">
      <div className="spread" style={{ alignItems: 'flex-start' }}>
        <div className="row" style={{ alignItems: 'flex-start' }}>
          <Avatar name="Patient" large />
          <div>
            <h3 style={{ fontSize: 16 }}>Demande de rendez-vous</h3>
            <div className="row" style={{ gap: 6, marginTop: 6, color: 'var(--ink-soft)', fontSize: 14 }}>
              <CalendarMonth size={18} /> {formatDateTime(appointment.startAt)}
            </div>
          </div>
        </div>
        <div className="row-wrap" style={{ justifyContent: 'flex-end' }}>
          <Button variant="accent" size="sm" icon={Check} loading={actions.confirm.isPending} onClick={() => run(() => actions.confirm.mutateAsync(appointment.id), 'Rendez-vous confirmé.')}>Accepter</Button>
          <Button variant="danger-soft" size="sm" icon={Close} onClick={() => setRejectOpen(true)}>Refuser</Button>
        </div>
      </div>
      {error ? <div style={{ marginTop: 12 }}><Alert variant="danger">{error}</Alert></div> : null}

      <Modal
        open={rejectOpen}
        title="Refuser la demande"
        onClose={() => setRejectOpen(false)}
        footer={
          <>
            <Button variant="ghost" onClick={() => setRejectOpen(false)}>Revenir</Button>
            <Button variant="danger" disabled={reason.trim().length < 3} loading={actions.reject.isPending} onClick={async () => {
              await run(() => actions.reject.mutateAsync({ id: appointment.id, reason: reason.trim() }), 'Demande refusée.');
              setRejectOpen(false);
            }}>Confirmer le refus</Button>
          </>
        }
      >
        <Field label="Motif du refus" hint="Obligatoire, au moins trois caractères.">
          <Textarea value={reason} onChange={(e) => setReason(e.target.value)} placeholder="Par exemple : créneau indisponible" />
        </Field>
      </Modal>
    </Card>
  );
}

const AGENDA = new Set(['CONFIRMED', 'IN_PROGRESS']);

export function DoctorAgendaPage() {
  const { data, isLoading, isError } = useMyAppointments();
  const items = (data?.content ?? []).filter((a) => AGENDA.has(a.status)).sort((a, b) => a.startAt.localeCompare(b.startAt));
  if (isLoading) return <Spinner />;

  return (
    <div className="stack">
      <PageHeader title="Mon agenda" subtitle="Vos consultations confirmées et en cours." />
      {isError ? (
        <Alert variant="danger">L'agenda n'a pas pu être chargé. Réessayez.</Alert>
      ) : null}
      {!data ? null : items.length === 0 ? (
        <Card className="card-pad">
          <EmptyState icon={CalendarMonth} title="Aucune consultation prévue" hint="Les rendez-vous acceptés apparaîtront ici." action={<Link to="/medecin" className="btn btn-soft">Voir les demandes</Link>} />
        </Card>
      ) : (
        <div className="stack">{items.map((a) => <AgendaRow key={a.id} appointment={a} />)}</div>
      )}
    </div>
  );
}

function AgendaRow({ appointment }: { appointment: AppointmentView }) {
  const actions = useAppointmentActions();
  const toast = useToast();
  const [error, setError] = useState('');

  async function run(fn: () => Promise<unknown>, okMsg: string) {
    setError('');
    try {
      await fn();
      toast.push(okMsg, 'ok');
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Action impossible.');
    }
  }

  return (
    <Card className="card-pad">
      <div className="spread" style={{ alignItems: 'flex-start' }}>
        <div className="row" style={{ alignItems: 'flex-start' }}>
          <Avatar name="Patient" large />
          <div>
            <div className="row-wrap" style={{ gap: 10, alignItems: 'center' }}>
              <h3 style={{ fontSize: 16 }}>Consultation</h3>
              <StatusBadge status={appointment.status} />
            </div>
            <div className="row" style={{ gap: 6, marginTop: 6, color: 'var(--ink-soft)', fontSize: 14 }}>
              <WatchLater size={18} /> {formatDateTime(appointment.startAt)}
            </div>
          </div>
        </div>
        <div className="row-wrap" style={{ justifyContent: 'flex-end' }}>
          {appointment.status === 'CONFIRMED' ? (
            <Button variant="accent" size="sm" icon={PlayCircleOutline} loading={actions.start.isPending} onClick={() => run(() => actions.start.mutateAsync(appointment.id), 'Consultation démarrée.')}>Démarrer</Button>
          ) : null}
          {appointment.status === 'IN_PROGRESS' ? (
            <>
              <Link to={`/consultation/${appointment.id}`} className="btn btn-accent btn-sm"><VoiceChat size={20} /> Salle</Link>
              <Button variant="soft" size="sm" icon={TaskAlt} loading={actions.end.isPending} onClick={() => run(() => actions.end.mutateAsync(appointment.id), 'Consultation terminée.')}>Terminer</Button>
            </>
          ) : null}
        </div>
      </div>
      {error ? <div style={{ marginTop: 12 }}><Alert variant="danger">{error}</Alert></div> : null}
    </Card>
  );
}

export function DoctorProfilePage() {
  return (
    <div className="stack">
      <PageHeader title="Mon espace" subtitle="Votre fiche publique, votre horaire et vos absences." />
      <ProfileCard />
      <ScheduleCard />
      <AbsencesCard />
    </div>
  );
}

const MODES: ConsultationMode[] = ['VIDEO', 'IN_PERSON', 'BOTH'];
const MODE_LABEL: Record<ConsultationMode, string> = { VIDEO: 'Téléconsultation', IN_PERSON: 'En cabinet', BOTH: 'Vidéo ou cabinet' };

interface ProfileFormState {
  displayName: string;
  bio: string;
  licenseNumber: string;
  consultationMode: ConsultationMode;
  specialtyCodes: string[];
}

function ProfileCard() {
  const profile = useMyProfile();
  const specialties = useSpecialties();
  // Seul ce code veut dire « pas encore de fiche » (contracts/errors/doctor-errors.json).
  const toCreate = profile.error instanceof ApiError && profile.error.code === 'DOC_PROFILE_NOT_FOUND';

  function retry() {
    void profile.refetch();
    void specialties.refetch();
  }

  if (profile.isLoading) return <Card className="card-pad"><Spinner /></Card>;
  const d = profile.data;
  // Sans la fiche actuelle, pas de formulaire : l'enregistrer remplacerait la vraie.
  if (!d && !toCreate) {
    return (
      <Card className="card-pad">
        <div className="stack">
          <h3 style={{ fontSize: 17 }}>Fiche publique</h3>
          <LoadError title="Votre fiche n'a pas pu être chargée." error={profile.error} onRetry={retry} />
        </div>
      </Card>
    );
  }
  return (
    <ProfileForm
      key={d?.id ?? 'new'}
      specialties={specialties.data ?? []}
      doctorId={d?.id ?? null}
      verificationStatus={d?.verificationStatus ?? null}
      toCreate={toCreate}
      initial={{
        displayName: d?.displayName ?? '',
        bio: d?.bio ?? '',
        licenseNumber: d?.licenseNumber ?? '',
        consultationMode: d?.consultationMode ?? 'VIDEO',
        specialtyCodes: d?.specialties.map((s) => s.code) ?? [],
      }}
    />
  );
}

function ProfileForm({
  initial,
  specialties,
  doctorId,
  verificationStatus,
  toCreate,
}: {
  initial: ProfileFormState;
  specialties: Specialty[];
  doctorId: string | null;
  verificationStatus: VerificationStatus | null;
  toCreate: boolean;
}) {
  const update = useUpdateProfile();
  const toast = useToast();
  const [form, setForm] = useState<ProfileFormState>(initial);
  const [error, setError] = useState('');

  function toggleSpec(code: string) {
    setForm((f) => ({ ...f, specialtyCodes: f.specialtyCodes.includes(code) ? f.specialtyCodes.filter((c) => c !== code) : [...f.specialtyCodes, code] }));
  }

  async function submit(e: React.FormEvent) {
    e.preventDefault();
    setError('');
    try {
      await update.mutateAsync({
        displayName: form.displayName,
        bio: form.bio || undefined,
        licenseNumber: form.licenseNumber,
        specialtyCodes: form.specialtyCodes,
        consultationMode: form.consultationMode,
      });
      toast.push('Fiche mise à jour.', 'ok');
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Mise à jour impossible.');
    }
  }

  return (
    <Card className="card-pad">
      <div className="stack">
        <div className="spread">
          <h3 style={{ fontSize: 17 }}>Fiche publique</h3>
          {verificationStatus ? <Badge variant={verificationStatus === 'VERIFIED' ? 'accent' : 'warn'}>{verificationStatus === 'VERIFIED' ? 'Vérifié' : 'En attente de vérification'}</Badge> : null}
        </div>
        {doctorId && verificationStatus !== 'VERIFIED' ? (
          <Alert variant="info" title="Les patients ne vous voient pas encore">
            Un administrateur doit valider votre fiche. En attendant, complétez votre numéro d'inscription, vos spécialités et vos horaires.
          </Alert>
        ) : null}
        {toCreate ? <Alert variant="info">Renseignez votre fiche ci dessous puis enregistrez.</Alert> : null}
        <form className="stack" onSubmit={submit}>
          <Field label="Nom affiché"><Input value={form.displayName} required minLength={3} onChange={(e) => setForm({ ...form, displayName: e.target.value })} /></Field>
          <Field label="Numéro d'inscription"><Input value={form.licenseNumber} required onChange={(e) => setForm({ ...form, licenseNumber: e.target.value.toUpperCase() })} placeholder="MA-GEN-10294" /></Field>
          <Field label="Présentation"><Textarea value={form.bio} maxLength={1000} onChange={(e) => setForm({ ...form, bio: e.target.value })} /></Field>
          <Field label="Mode de consultation">
            <Select value={form.consultationMode} onChange={(e) => setForm({ ...form, consultationMode: e.target.value as ConsultationMode })}>
              {MODES.map((m) => <option key={m} value={m}>{MODE_LABEL[m]}</option>)}
            </Select>
          </Field>
          <Field label="Spécialités (une à trois)">
            <div className="row-wrap">
              {specialties.map((s) => (
                <button type="button" key={s.code} className={form.specialtyCodes.includes(s.code) ? 'badge badge-primary' : 'badge'} style={{ cursor: 'pointer' }} onClick={() => toggleSpec(s.code)}>
                  {s.name}
                </button>
              ))}
            </div>
          </Field>
          {error ? <Alert variant="danger">{error}</Alert> : null}
          <div><Button type="submit" loading={update.isPending} disabled={form.specialtyCodes.length < 1}>Enregistrer la fiche</Button></div>
        </form>
      </div>
    </Card>
  );
}

function ScheduleCard() {
  const schedule = useMySchedule();
  if (schedule.isLoading) return <Card className="card-pad"><Spinner /></Card>;
  const d = schedule.data;
  // Sans l'horaire actuel, pas de formulaire : l'enregistrer effacerait les plages existantes.
  if (!d) {
    return (
      <Card className="card-pad">
        <div className="stack">
          <h3 style={{ fontSize: 17 }}>Horaire hebdomadaire</h3>
          <LoadError title="Votre horaire n'a pas pu être chargé." error={schedule.error} onRetry={() => void schedule.refetch()} />
        </div>
      </Card>
    );
  }
  return (
    <ScheduleForm
      key={d.version}
      initialTimezone={d.timezone}
      initialDuration={d.slotDurationMinutes}
      initialSlots={d.weeklySlots}
    />
  );
}

function ScheduleForm({
  initialTimezone,
  initialDuration,
  initialSlots,
}: {
  initialTimezone: string;
  initialDuration: number;
  initialSlots: WeeklySlot[];
}) {
  const replace = useReplaceSchedule();
  const toast = useToast();
  const [timezone, setTimezone] = useState(initialTimezone);
  const [duration, setDuration] = useState(initialDuration);
  const [slots, setSlots] = useState<WeeklySlot[]>(initialSlots);
  const [error, setError] = useState('');

  function addSlot() {
    setSlots((s) => [...s, { dayOfWeek: 'MONDAY', start: '09:00', end: '12:00' }]);
  }
  function update(i: number, patch: Partial<WeeklySlot>) {
    setSlots((s) => s.map((slot, idx) => (idx === i ? { ...slot, ...patch } : slot)));
  }
  function remove(i: number) {
    setSlots((s) => s.filter((_, idx) => idx !== i));
  }

  async function submit(e: React.FormEvent) {
    e.preventDefault();
    setError('');
    try {
      await replace.mutateAsync({ timezone, slotDurationMinutes: duration, weeklySlots: slots });
      toast.push('Horaire enregistré.', 'ok');
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Enregistrement impossible.');
    }
  }

  return (
    <Card className="card-pad">
      <form className="stack" onSubmit={submit}>
        <h3 style={{ fontSize: 17 }}>Horaire hebdomadaire</h3>
        <div className="grid grid-2">
          <Field label="Fuseau horaire"><Input value={timezone} onChange={(e) => setTimezone(e.target.value)} /></Field>
          <Field label="Durée d'un créneau (min)"><Input type="number" min={10} max={120} step={5} value={duration} onChange={(e) => setDuration(Number(e.target.value))} /></Field>
        </div>
        <div className="stack" style={{ gap: 16 }}>
          {slots.map((slot, i) => (
            <div key={i} className="row-wrap" style={{ gap: 8 }}>
              <Select value={slot.dayOfWeek} onChange={(e) => update(i, { dayOfWeek: e.target.value as DayOfWeek })} style={{ maxWidth: 150 }}>
                {DAYS.map((d) => <option key={d.code} value={d.code}>{d.label}</option>)}
              </Select>
              <Input type="time" value={slot.start} onChange={(e) => update(i, { start: e.target.value })} style={{ maxWidth: 130 }} />
              <Input type="time" value={slot.end} onChange={(e) => update(i, { end: e.target.value })} style={{ maxWidth: 130 }} />
              <Button type="button" variant="danger-soft" size="sm" icon={DeleteOutline} onClick={() => remove(i)}>Retirer</Button>
            </div>
          ))}
          <div><Button type="button" variant="soft" size="sm" icon={Add} onClick={addSlot}>Ajouter une plage</Button></div>
        </div>
        {error ? <Alert variant="danger">{error}</Alert> : null}
        <div><Button type="submit" loading={replace.isPending}>Enregistrer l'horaire</Button></div>
      </form>
    </Card>
  );
}

function AbsencesCard() {
  const schedule = useMySchedule();
  const add = useAddAbsence();
  const remove = useRemoveAbsence();
  const toast = useToast();
  const [from, setFrom] = useState('');
  const [to, setTo] = useState('');
  const [reason, setReason] = useState('');
  const [error, setError] = useState('');
  const absences = useMemo(() => schedule.data?.absences ?? [], [schedule.data]);

  async function removeOne(id: string) {
    setError('');
    try {
      await remove.mutateAsync(id);
      toast.push('Absence retirée.', 'ok');
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Suppression impossible.');
    }
  }

  async function submit(e: React.FormEvent) {
    e.preventDefault();
    setError('');
    if (!from || !to) return;
    try {
      await add.mutateAsync({ from: moroccoToIso(from), to: moroccoToIso(to), reason: reason || undefined });
      toast.push('Absence enregistrée.', 'ok');
      setFrom('');
      setTo('');
      setReason('');
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Enregistrement impossible.');
    }
  }

  return (
    <Card className="card-pad">
      <div className="stack">
        <h3 style={{ fontSize: 17 }}>Absences</h3>
        {schedule.isLoading ? (
          <Spinner />
        ) : !schedule.data ? (
          <LoadError title="Vos absences n'ont pas pu être chargées." error={schedule.error} onRetry={() => void schedule.refetch()} />
        ) : absences.length > 0 ? (
          <div className="stack" style={{ gap: 8 }}>
            {absences.map((a) => (
              <div key={a.id} className="spread" style={{ paddingBottom: 8, borderBottom: '1px solid var(--line)' }}>
                <span>{formatShortDate(a.from)} au {formatShortDate(a.to)}{a.reason ? ` · ${a.reason}` : ''}</span>
                <Button variant="danger-soft" size="sm" icon={DeleteOutline} loading={remove.isPending} onClick={() => removeOne(a.id)}>Retirer</Button>
              </div>
            ))}
          </div>
        ) : <p className="muted">Aucune absence déclarée.</p>}
        <form className="stack" onSubmit={submit}>
          <div className="grid grid-2">
            <Field label="Du"><Input type="datetime-local" value={from} onChange={(e) => setFrom(e.target.value)} /></Field>
            <Field label="Au"><Input type="datetime-local" value={to} onChange={(e) => setTo(e.target.value)} /></Field>
          </div>
          <Field label="Motif (privé, facultatif)"><Input value={reason} maxLength={200} onChange={(e) => setReason(e.target.value)} /></Field>
          {error ? <Alert variant="danger">{error}</Alert> : null}
          <div><Button type="submit" icon={Add} loading={add.isPending} disabled={!from || !to}>Déclarer une absence</Button></div>
        </form>
      </div>
    </Card>
  );
}
