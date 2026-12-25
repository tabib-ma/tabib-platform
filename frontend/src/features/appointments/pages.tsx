import { useMemo, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router';
import { ExternalLink } from 'lucide-react';
import {
  CalendarMonth,
  ChevronLeft,
  EventBusy,
  QuestionAnswer,
  Search,
  Stethoscope,
  VoiceChat,
} from '../../shared/ui/icons';
import { ApiError, isMissing } from '../../shared/api';
import type { AppointmentView } from '../../shared/api/types';
import { formatDateTime } from '../../shared/lib';
import { useAuth } from '../auth';
import { useDoctor } from '../doctors/hooks';
import { Alert, Avatar, Button, Card, EmptyState, Field, LoadError, Modal, PageHeader, Spinner, StatusBadge, Textarea, useToast } from '../../shared/ui';
import { useAppointment, useAppointmentActions, useConsultationJoin, useMyAppointments } from './hooks';

const UPCOMING = new Set(['PENDING', 'CONFIRMED', 'IN_PROGRESS']);

export function PatientHome() {
  const { user } = useAuth();
  const { data, isLoading, isError } = useMyAppointments();
  const next = useMemo(
    () => (data?.content ?? []).filter((a) => UPCOMING.has(a.status)).sort((a, b) => a.startAt.localeCompare(b.startAt))[0],
    [data],
  );

  const actions = [
    { to: '/app/assistant', icon: QuestionAnswer, title: 'Décrire mon besoin', text: "L'assistant vous oriente vers la bonne spécialité." },
    { to: '/app/medecins', icon: Search, title: 'Trouver un médecin', text: 'Parcourez les praticiens vérifiés et leurs créneaux.' },
    { to: '/app/rendez-vous', icon: Stethoscope, title: 'Mes rendez-vous', text: 'Suivez vos demandes et rejoignez vos consultations.' },
  ];

  return (
    <div className="stack">
      <div className="hero band">
        <h1>Bonjour {user?.firstName}, comment pouvons nous vous aider ?</h1>
        <p>Orientation, prise de rendez-vous et téléconsultation, au même endroit.</p>
      </div>

      <div className="grid grid-3">
        {actions.map((a) => (
          <Link key={a.to} to={a.to} style={{ textDecoration: 'none', display: 'grid' }}>
            <Card className="card-pad card-lift">
              <div className="stack">
                <span className="avatar"><a.icon size={24} /></span>
                <h3 style={{ fontSize: 17 }}>{a.title}</h3>
                <p className="muted" style={{ fontSize: 14 }}>{a.text}</p>
              </div>
            </Card>
          </Link>
        ))}
      </div>

      <h3 style={{ fontSize: 17, marginTop: 8 }}>Votre prochain rendez-vous</h3>
      {isLoading ? (
        <Spinner />
      ) : isError || !data ? (
        <Alert variant="danger">Vos rendez-vous n'ont pas pu être chargés. Réessayez.</Alert>
      ) : null}
      {next ? (
        <PatientAppointmentRow appointment={next} />
      ) : data && !isError ? (
        <Card className="card-pad">
          <EmptyState icon={CalendarMonth} title="Aucun rendez-vous à venir" hint="Commencez par décrire votre besoin ou cherchez un médecin." action={<Link to="/app/assistant" className="btn btn-primary">Décrire mon besoin</Link>} />
        </Card>
      ) : null}
    </div>
  );
}

export function PatientAppointmentRow({ appointment }: { appointment: AppointmentView }) {
  const doctor = useDoctor(appointment.doctorName ? '' : appointment.doctorId);
  const name = appointment.doctorName ?? doctor.data?.displayName ?? 'Votre médecin';
  const actions = useAppointmentActions();
  const toast = useToast();
  const [cancelOpen, setCancelOpen] = useState(false);
  const [reason, setReason] = useState('');
  const [error, setError] = useState('');

  async function cancel() {
    setError('');
    try {
      await actions.cancel.mutateAsync({ id: appointment.id, reason: reason || undefined });
      toast.push('Rendez-vous annulé.', 'ok');
      setCancelOpen(false);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Annulation impossible.');
    }
  }

  return (
    <Card className="card-pad">
      <div className="spread" style={{ alignItems: 'flex-start' }}>
        <div className="row" style={{ alignItems: 'flex-start' }}>
          <Avatar name={name} large />
          <div>
            <div className="row-wrap" style={{ gap: 10, alignItems: 'center' }}>
              <h3 style={{ fontSize: 16 }}>{name}</h3>
              <StatusBadge status={appointment.status} />
            </div>
            <div className="row" style={{ gap: 6, marginTop: 8, color: 'var(--ink-soft)', fontSize: 14 }}>
              <CalendarMonth size={18} /> {formatDateTime(appointment.startAt)}
            </div>
          </div>
        </div>
        <div className="row-wrap" style={{ justifyContent: 'flex-end' }}>
          {appointment.status === 'IN_PROGRESS' ? (
            <Link to={`/consultation/${appointment.id}`} className="btn btn-accent btn-sm"><VoiceChat size={20} /> Rejoindre</Link>
          ) : null}
          {appointment.status === 'PENDING' || appointment.status === 'CONFIRMED' ? (
            <Button variant="danger-soft" size="sm" onClick={() => setCancelOpen(true)}>Annuler</Button>
          ) : null}
        </div>
      </div>

      <Modal
        open={cancelOpen}
        title="Annuler le rendez-vous"
        onClose={() => setCancelOpen(false)}
        footer={
          <>
            <Button variant="ghost" onClick={() => setCancelOpen(false)}>Revenir</Button>
            <Button
              variant="danger"
              loading={actions.cancel.isPending}
              onClick={cancel}
            >
              Confirmer l'annulation
            </Button>
          </>
        }
      >
        <div className="stack">
          <p className="muted">Vous pouvez indiquer un motif, c'est facultatif.</p>
          <Field label="Motif">
            <Textarea value={reason} onChange={(e) => setReason(e.target.value)} placeholder="Par exemple : empêchement" />
          </Field>
          {error ? <Alert variant="danger">{error}</Alert> : null}
        </div>
      </Modal>
    </Card>
  );
}

export function MyAppointmentsPage() {
  const { data, isLoading, isError } = useMyAppointments();
  // Hors ligne, la requête attend le réseau : ni erreur ni données, mais pas une liste vide pour autant.
  const failed = isError || !data;
  const items = data?.content ?? [];
  const upcoming = items.filter((a) => UPCOMING.has(a.status)).sort((a, b) => a.startAt.localeCompare(b.startAt));
  const past = items.filter((a) => !UPCOMING.has(a.status)).sort((a, b) => b.startAt.localeCompare(a.startAt));

  if (isLoading) return <Spinner />;

  return (
    <div className="stack">
      <PageHeader title="Mes rendez-vous" subtitle="Vos demandes, confirmations et consultations." actions={<Link to="/app/medecins" className="btn btn-primary btn-sm"><CalendarMonth size={20} /> Nouveau rendez-vous</Link>} />

      {failed ? <Alert variant="danger">Vos rendez-vous n'ont pas pu être chargés. Réessayez.</Alert> : null}

      {items.length === 0 && !failed ? (
        <Card className="card-pad">
          <EmptyState icon={EventBusy} title="Vous n'avez pas encore de rendez-vous" action={<Link to="/app/medecins" className="btn btn-primary">Trouver un médecin</Link>} />
        </Card>
      ) : null}

      {upcoming.length > 0 ? (
        <div className="stack">
          <h3 style={{ fontSize: 16 }}>À venir</h3>
          {upcoming.map((a) => (
            <PatientAppointmentRow key={a.id} appointment={a} />
          ))}
        </div>
      ) : null}

      {past.length > 0 ? (
        <div className="stack">
          <h3 style={{ fontSize: 16, marginTop: 8 }}>Historique</h3>
          {past.map((a) => (
            <PatientAppointmentRow key={a.id} appointment={a} />
          ))}
        </div>
      ) : null}
    </div>
  );
}

export function ConsultationRoomPage() {
  const { id = '' } = useParams();
  const navigate = useNavigate();
  const { data, isLoading, error, refetch } = useAppointment(id);
  const open = data?.status === 'IN_PROGRESS';
  const join = useConsultationJoin(id, Boolean(open));
  const doctor = useDoctor(data && !data.doctorName ? data.doctorId : '');
  // Seul ce code veut dire « pas encore » ; sans lui, une salle absente est une panne.
  const tooEarly = join.error instanceof ApiError && join.error.code === 'APPT_OUTSIDE_CONSULTATION_WINDOW';

  if (isLoading) return <Spinner />;
  if (!data) {
    return (
      <div className="container main-area">
        <Card className="card-pad">
          {isMissing(error) ? (
            <EmptyState icon={EventBusy} title="Consultation introuvable" action={<Button onClick={() => navigate('/app/rendez-vous')}>Mes rendez-vous</Button>} />
          ) : (
            <LoadError
              title="La consultation n'a pas pu être chargée."
              error={error}
              onRetry={() => void refetch()}
              action={<Button variant="soft" onClick={() => navigate('/app/rendez-vous')}>Mes rendez-vous</Button>}
            />
          )}
        </Card>
      </div>
    );
  }

  return (
    <div className="container main-area">
      <div className="stack">
        <button className="btn btn-link" style={{ alignSelf: 'flex-start' }} onClick={() => navigate(-1)}>
          <ChevronLeft size={20} /> Retour
        </button>
        <PageHeader title="Téléconsultation" subtitle={`${data.doctorName ?? doctor.data?.displayName ?? 'Votre médecin'} · ${formatDateTime(data.startAt)}`} />
        {open && join.data ? (
          <>
            {/* meet.jit.si limite la durée des salles intégrées : l'onglet séparé n'a pas cette limite. */}
            <a href={join.data.roomUrl} target="_blank" rel="noopener noreferrer" className="btn btn-soft" style={{ alignSelf: 'flex-start' }}>
              <ExternalLink size={16} /> Ouvrir la salle dans un nouvel onglet
            </a>
            <Card className="card-pad" style={{ padding: 0, overflow: 'hidden' }}>
              <iframe
                title="Salle de téléconsultation"
                src={join.data.roomUrl}
                allow="camera; microphone; fullscreen; display-capture"
                style={{ width: '100%', height: '70vh', border: 'none', display: 'block' }}
              />
            </Card>
          </>
        ) : open && join.isLoading ? (
          <Spinner />
        ) : open && !tooEarly ? (
          <Card className="card-pad">
            <LoadError title="La salle n'a pas pu être ouverte." error={join.error} onRetry={() => void join.refetch()} />
          </Card>
        ) : (
          <Alert variant="info" title="La salle n'est pas encore ouverte">
            La téléconsultation s'ouvrira lorsque le médecin l'aura démarrée. Vous pourrez alors rejoindre depuis cette page.
          </Alert>
        )}
      </div>
    </div>
  );
}
