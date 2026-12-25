import { useMemo, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router';
import { ChevronLeft, EventBusy, Search, SearchOff, Stethoscope, VoiceChat, WatchLater } from '../../shared/ui/icons';
import { ApiError, isMissing } from '../../shared/api';
import type { SlotTime } from '../../shared/api/types';
import { cn, formatDay, formatTime, groupByDay, uuid } from '../../shared/lib';
import { Alert, Avatar, Badge, Button, Card, EmptyState, Field, Input, LoadError, Modal, PageHeader, Select, Spinner, Textarea, useToast } from '../../shared/ui';
import { useBookAppointment } from '../appointments/hooks';
import { DoctorCard, modeLabel, specialtyNames } from './components';
import { useDoctor, useDoctors, useFreeSlots, useSpecialties } from './hooks';

function rangeIso(): { from: string; to: string } {
  const now = new Date();
  const to = new Date(now.getTime() + 14 * 86400000);
  return { from: now.toISOString(), to: to.toISOString() };
}

export function DoctorsPage() {
  const [q, setQ] = useState('');
  const [specialty, setSpecialty] = useState('');
  const specialties = useSpecialties();
  const doctors = useDoctors({ specialty: specialty || undefined });

  const list = (doctors.data?.content ?? []).filter((d) =>
    q ? d.displayName.toLowerCase().includes(q.toLowerCase()) : true,
  );

  // Les deux tombent ensemble : sans les spécialités, le filtre resterait vide après la panne.
  function retry() {
    void doctors.refetch();
    void specialties.refetch();
  }

  return (
    <div className="stack">
      <PageHeader title="Trouver un médecin" subtitle="Des praticiens vérifiés, en téléconsultation." />
      <Card className="card-pad">
        <div className="row-wrap">
          <div className="input-icon grow" style={{ minWidth: 240 }}>
            <Search className="ic" size={20} />
            <Input className="input" aria-label="Nom du médecin" placeholder="Nom du médecin" value={q} onChange={(e) => setQ(e.target.value)} />
          </div>
          <Select aria-label="Spécialité" value={specialty} onChange={(e) => setSpecialty(e.target.value)} style={{ maxWidth: 260 }}>
            <option value="">Toutes les spécialités</option>
            {specialties.data?.map((s) => (
              <option key={s.code} value={s.code}>{s.name}</option>
            ))}
          </Select>
        </div>
      </Card>

      {doctors.isLoading ? (
        <Spinner />
      ) : !doctors.data ? (
        <Card className="card-pad">
          <LoadError title="Les médecins n'ont pas pu être chargés." error={doctors.error} onRetry={retry} />
        </Card>
      ) : list.length > 0 ? (
        <div className="grid grid-2">
          {list.map((d) => (
            <DoctorCard key={d.id} doctor={d} />
          ))}
        </div>
      ) : (
        <Card className="card-pad">
          <EmptyState icon={SearchOff} title="Aucun médecin trouvé" hint="Modifiez votre recherche ou changez de spécialité." />
        </Card>
      )}
    </div>
  );
}

function SlotPicker({ slots, selected, onSelect }: { slots: SlotTime[]; selected?: string; onSelect: (slot: SlotTime) => void }) {
  const days = useMemo(() => groupByDay(slots), [slots]);
  if (slots.length === 0) {
    return <EmptyState icon={EventBusy} title="Aucun créneau disponible" hint="Revenez un peu plus tard." />;
  }
  return (
    <div className="stack">
      {days.map((group) => (
        <div key={group.day} className="stack" style={{ gap: 10 }}>
          <div style={{ fontWeight: 700 }}>{formatDay(group.day + 'T12:00:00Z')}</div>
          <div className="slots">
            {group.items.map((slot) => (
              <button key={slot.startAt} className={cn('slot', selected === slot.startAt && 'selected')} onClick={() => onSelect(slot)}>
                {formatTime(slot.startAt)}
              </button>
            ))}
          </div>
        </div>
      ))}
    </div>
  );
}

export function DoctorDetailPage() {
  const { id = '' } = useParams();
  const navigate = useNavigate();
  const toast = useToast();
  const doctor = useDoctor(id);
  const { from, to } = useMemo(() => rangeIso(), []);
  const slots = useFreeSlots(id, from, to);
  const booking = useBookAppointment();

  const [slot, setSlot] = useState<SlotTime | null>(null);
  const [reason, setReason] = useState('');
  const [idemKey, setIdemKey] = useState('');
  const [error, setError] = useState('');

  function openConfirm(next: SlotTime) {
    setSlot(next);
    setError('');
    setIdemKey(uuid());
  }

  function closeConfirm() {
    setSlot(null);
    setError('');
  }

  async function confirm() {
    if (!slot) return;
    setError('');
    try {
      await booking.mutateAsync({ doctorId: id, startAt: slot.startAt, reason: reason || undefined, idempotencyKey: idemKey });
      toast.push('Votre demande de rendez-vous a été envoyée.', 'ok');
      setSlot(null);
      navigate('/app/rendez-vous');
    } catch (err) {
      // Créneau pris entre-temps : retour à la liste, rechargée par useBookAppointment.
      if (err instanceof ApiError && err.code === 'APPT_SLOT_TAKEN') {
        setSlot(null);
        // Visible même si la liste est longue et défilée.
        toast.push(err.message, 'bad');
      }
      setError(err instanceof ApiError ? err.message : 'Réservation impossible pour le moment.');
    }
  }

  function retry() {
    void doctor.refetch();
    void slots.refetch();
  }

  if (doctor.isLoading) return <Spinner />;
  const missing = isMissing(doctor.error);
  if (missing || !doctor.data) {
    const back = <Link to="/app/medecins" className="btn btn-soft">Retour à la recherche</Link>;
    return (
      <Card className="card-pad">
        {missing ? (
          <EmptyState icon={SearchOff} title="Médecin introuvable" action={back} />
        ) : (
          <LoadError title="La fiche du médecin n'a pas pu être chargée." error={doctor.error} onRetry={retry} action={back} />
        )}
      </Card>
    );
  }

  const d = doctor.data;

  return (
    <div className="stack">
      <Link to="/app/medecins" className="btn btn-link" style={{ alignSelf: 'flex-start' }}>
        <ChevronLeft size={20} /> Retour aux médecins
      </Link>
      <div className="grid grid-detail">
        <Card className="card-pad">
          <div className="stack">
            <div className="row" style={{ alignItems: 'flex-start' }}>
              <Avatar name={d.displayName} large />
              <div className="grow">
                <div className="spread">
                  <h2 style={{ fontSize: 21 }}>{d.displayName}</h2>
                  <Badge variant="accent">Vérifié</Badge>
                </div>
                <div className="muted">{specialtyNames(d)}</div>
              </div>
            </div>
            <div className="row-wrap" style={{ gap: 8 }}>
              <span className="badge"><VoiceChat size={16} /> {modeLabel(d.consultationMode)}</span>
              <span className="badge"><WatchLater size={16} /> {d.slotDurationMinutes} min</span>
            </div>
            {d.bio ? <><div className="divider" /><p className="soft">{d.bio}</p></> : null}
          </div>
        </Card>

        <Card className="card-pad">
          <div className="stack">
            <h3 style={{ fontSize: 17 }}>Choisir un créneau</h3>
            {error && !slot ? <Alert variant="danger">{error}</Alert> : null}
            {slots.isLoading ? (
              <Spinner />
            ) : slots.data ? (
              <SlotPicker slots={slots.data} selected={slot?.startAt} onSelect={openConfirm} />
            ) : (
              <LoadError title="Les créneaux n'ont pas pu être chargés." error={slots.error} onRetry={() => void slots.refetch()} />
            )}
          </div>
        </Card>
      </div>

      <Modal
        open={Boolean(slot)}
        title="Confirmer la demande de rendez-vous"
        onClose={closeConfirm}
        footer={
          <>
            <Button variant="ghost" onClick={closeConfirm}>Annuler</Button>
            <Button onClick={confirm} loading={booking.isPending}>Confirmer la demande</Button>
          </>
        }
      >
        <div className="stack">
          {error ? <Alert variant="danger">{error}</Alert> : null}
          <div className="alert alert-info">
            <Stethoscope className="alert-ic" size={20} />
            <div>
              <strong>{d.displayName}</strong>
              {slot ? <span>{formatDay(slot.startAt)} à {formatTime(slot.startAt)}</span> : null}
            </div>
          </div>
          <Field label="Motif de la consultation" hint="Facultatif. Il reste confidentiel et chiffré au repos.">
            <Textarea value={reason} onChange={(e) => setReason(e.target.value)} placeholder="Décrivez brièvement votre besoin" />
          </Field>
        </div>
      </Modal>
    </div>
  );
}
