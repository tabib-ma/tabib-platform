import { useMemo, useState } from 'react';
import {
  BadgeCheck,
  CalendarClock,
  CheckCircle2,
  Plus,
  ShieldCheck,
  Trash2,
  XCircle,
} from 'lucide-react';
import { ApiError } from '../../shared/api';
import type { AppointmentStatus, Role, UserStatus } from '../../shared/api/types';
import { fullName } from '../../shared/lib';
import {
  Alert,
  Avatar,
  Badge,
  Button,
  Card,
  EmptyState,
  Field,
  Input,
  PageHeader,
  Select,
  Spinner,
  Stat,
  useToast,
} from '../../shared/ui';
import {
  useAdminSpecialties,
  useChangeUserStatus,
  useCreateSpecialty,
  useDeleteSpecialty,
  useStats,
  useUsers,
  useVerifyDoctor,
} from './hooks';

const ROLE_LABEL: Record<Role, string> = { PATIENT: 'Patient', DOCTOR: 'Médecin', ADMIN: 'Administrateur' };
const COUNTED: AppointmentStatus[] = ['PENDING', 'CONFIRMED', 'IN_PROGRESS', 'COMPLETED', 'CANCELLED', 'REJECTED', 'NO_SHOW'];
const COUNT_LABEL: Record<AppointmentStatus, string> = {
  PENDING: 'En attente',
  CONFIRMED: 'Confirmés',
  IN_PROGRESS: 'En cours',
  COMPLETED: 'Terminés',
  CANCELLED: 'Annulés',
  REJECTED: 'Refusés',
  NO_SHOW: 'Absences',
};

function isoDay(d: Date): string {
  return d.toISOString().slice(0, 10);
}

const TODAY = new Date();
const DEFAULT_TO = isoDay(TODAY);
const DEFAULT_FROM = isoDay(new Date(TODAY.getTime() - 6 * 86400000));

export function AdminStatsPage() {
  const [from, setFrom] = useState(DEFAULT_FROM);
  const [to, setTo] = useState(DEFAULT_TO);

  const stats = useStats(from, to);
  const totals = useMemo(() => {
    const acc: Partial<Record<AppointmentStatus, number>> = {};
    for (const day of stats.data?.days ?? []) {
      for (const s of COUNTED) acc[s] = (acc[s] ?? 0) + (day.counts[s] ?? 0);
    }
    return acc;
  }, [stats.data]);

  const grandTotal = COUNTED.reduce((sum, s) => sum + (totals[s] ?? 0), 0);

  return (
    <div className="stack">
      <PageHeader title="Vue d'ensemble" subtitle="L'activité des rendez-vous sur la période." />
      <Card className="card-pad">
        <div className="row-wrap">
          <Field label="Du"><Input type="date" value={from} onChange={(e) => setFrom(e.target.value)} /></Field>
          <Field label="Au"><Input type="date" value={to} onChange={(e) => setTo(e.target.value)} /></Field>
        </div>
      </Card>

      {stats.isLoading || !from ? (
        <Spinner />
      ) : stats.isError ? (
        <Alert variant="danger">Les indicateurs n'ont pas pu être chargés. Réessayez.</Alert>
      ) : (
        <>
          <div className="grid grid-4">
            <Stat label="Rendez-vous au total" value={grandTotal} icon={CalendarClock} />
            <Stat label="Terminés" value={totals.COMPLETED ?? 0} icon={CheckCircle2} />
            <Stat label="En attente" value={totals.PENDING ?? 0} icon={BadgeCheck} />
            <Stat label="Annulés ou refusés" value={(totals.CANCELLED ?? 0) + (totals.REJECTED ?? 0)} icon={XCircle} />
          </div>
          <Card className="card-pad">
            <h3 style={{ fontSize: 16, marginBottom: 14 }}>Répartition par statut</h3>
            <div className="stack" style={{ gap: 10 }}>
              {COUNTED.map((s) => (
                <div key={s} className="spread">
                  <span>{COUNT_LABEL[s]}</span>
                  <strong>{totals[s] ?? 0}</strong>
                </div>
              ))}
            </div>
          </Card>
        </>
      )}
    </div>
  );
}

export function AdminVerificationPage() {
  const verify = useVerifyDoctor();
  const toast = useToast();
  const [doctorId, setDoctorId] = useState('');
  const [status, setStatus] = useState<'VERIFIED' | 'REJECTED'>('VERIFIED');
  const [comment, setComment] = useState('');
  const [error, setError] = useState('');

  async function submit(e: React.FormEvent) {
    e.preventDefault();
    setError('');
    try {
      const d = await verify.mutateAsync({ id: doctorId.trim(), status, comment: comment || undefined });
      toast.push(`${d.displayName} : ${status === 'VERIFIED' ? 'vérifié' : 'refusé'}.`, 'ok');
      setDoctorId('');
      setComment('');
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Action impossible.');
    }
  }

  return (
    <div className="stack">
      <PageHeader title="Vérification des médecins" subtitle="Validez ou refusez un médecin par son identifiant." />
      <Card className="card-pad" style={{ maxWidth: 620 }}>
        <form className="stack" onSubmit={submit}>
          <Field label="Identifiant du médecin" hint="UUID de la fiche médecin à traiter.">
            <Input value={doctorId} required onChange={(e) => setDoctorId(e.target.value)} placeholder="doc-5" />
          </Field>
          <Field label="Décision">
            <Select value={status} onChange={(e) => setStatus(e.target.value as 'VERIFIED' | 'REJECTED')}>
              <option value="VERIFIED">Vérifier</option>
              <option value="REJECTED">Refuser</option>
            </Select>
          </Field>
          <Field label="Commentaire" hint={status === 'REJECTED' ? 'Obligatoire en cas de refus.' : 'Facultatif.'}>
            <Input value={comment} onChange={(e) => setComment(e.target.value)} />
          </Field>
          {error ? <Alert variant="danger">{error}</Alert> : null}
          <div>
            <Button type="submit" icon={ShieldCheck} loading={verify.isPending} disabled={!doctorId.trim() || (status === 'REJECTED' && !comment.trim())}>
              Appliquer la décision
            </Button>
          </div>
        </form>
      </Card>
    </div>
  );
}

export function AdminAccountsPage() {
  const [role, setRole] = useState<'' | Role>('');
  const [status, setStatus] = useState<'' | UserStatus>('');
  const [page, setPage] = useState(0);
  const users = useUsers({ role: role || undefined, status: status || undefined, page });
  const toggle = useChangeUserStatus();
  const toast = useToast();

  const data = users.data;
  const totalPages = data ? Math.max(1, Math.ceil(data.totalElements / data.size)) : 1;

  return (
    <div className="stack">
      <PageHeader title="Comptes" subtitle="Activez ou suspendez les comptes de la plateforme." />
      <Card className="card-pad">
        <div className="row-wrap">
          <Select value={role} onChange={(e) => { setRole(e.target.value as '' | Role); setPage(0); }} style={{ maxWidth: 200 }}>
            <option value="">Tous les rôles</option>
            <option value="PATIENT">Patients</option>
            <option value="DOCTOR">Médecins</option>
            <option value="ADMIN">Administrateurs</option>
          </Select>
          <Select value={status} onChange={(e) => { setStatus(e.target.value as '' | UserStatus); setPage(0); }} style={{ maxWidth: 200 }}>
            <option value="">Tous les statuts</option>
            <option value="ACTIVE">Actifs</option>
            <option value="DISABLED">Suspendus</option>
          </Select>
        </div>
      </Card>

      {users.isLoading ? (
        <Spinner />
      ) : users.isError ? (
        <Alert variant="danger">Les comptes n'ont pas pu être chargés. Réessayez.</Alert>
      ) : (data?.content.length ?? 0) === 0 ? (
        <Card className="card-pad"><EmptyState icon={BadgeCheck} title="Aucun compte" /></Card>
      ) : (
        <Card className="card-pad" style={{ padding: 0, overflow: 'hidden' }}>
          <table className="table">
            <thead><tr><th>Nom</th><th>Rôle</th><th>Statut</th><th style={{ textAlign: 'right' }}>Action</th></tr></thead>
            <tbody>
              {data?.content.map((u) => {
                const name = fullName(u.firstName, u.lastName);
                const active = u.status === 'ACTIVE';
                return (
                  <tr key={u.id}>
                    <td>
                      <div className="row">
                        <Avatar name={name} />
                        <div><div style={{ fontWeight: 600 }}>{name}</div><div className="muted" style={{ fontSize: 13 }}>{u.email}</div></div>
                      </div>
                    </td>
                    <td>{u.roles.map((r) => ROLE_LABEL[r]).join(', ')}</td>
                    <td>{active ? <Badge variant="accent">Actif</Badge> : <Badge variant="danger">Suspendu</Badge>}</td>
                    <td style={{ textAlign: 'right' }}>
                      <Button
                        variant={active ? 'danger-soft' : 'soft'}
                        size="sm"
                        loading={toggle.isPending && toggle.variables?.id === u.id}
                        onClick={async () => {
                          try {
                            await toggle.mutateAsync({ id: u.id, status: active ? 'DISABLED' : 'ACTIVE' });
                            toast.push(active ? 'Compte suspendu.' : 'Compte réactivé.', 'ok');
                          } catch (err) {
                            toast.push(err instanceof ApiError ? err.message : 'Action impossible.', 'bad');
                          }
                        }}
                      >
                        {active ? 'Suspendre' : 'Réactiver'}
                      </Button>
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </Card>
      )}

      {totalPages > 1 ? (
        <div className="row" style={{ justifyContent: 'center', gap: 12 }}>
          <Button variant="ghost" size="sm" disabled={page === 0} onClick={() => setPage((p) => p - 1)}>Précédent</Button>
          <span className="muted">Page {page + 1} / {totalPages}</span>
          <Button variant="ghost" size="sm" disabled={page + 1 >= totalPages} onClick={() => setPage((p) => p + 1)}>Suivant</Button>
        </div>
      ) : null}
    </div>
  );
}

export function AdminSpecialtiesPage() {
  const specialties = useAdminSpecialties();
  const create = useCreateSpecialty();
  const remove = useDeleteSpecialty();
  const toast = useToast();
  const [code, setCode] = useState('');
  const [name, setName] = useState('');
  const [error, setError] = useState('');

  if (specialties.isLoading) return <Spinner />;

  return (
    <div className="stack">
      <PageHeader title="Spécialités" subtitle="Le référentiel des spécialités proposées." />
      <div className="grid" style={{ gridTemplateColumns: '1.3fr 1fr', alignItems: 'start' }}>
        <Card className="card-pad">
          <div className="stack" style={{ gap: 10 }}>
            {(specialties.data ?? []).map((s) => (
              <div key={s.code} className="spread" style={{ paddingBottom: 10, borderBottom: '1px solid var(--line)' }}>
                <div><span style={{ fontWeight: 600 }}>{s.name}</span> <Badge>{s.code}</Badge></div>
                <Button variant="danger-soft" size="sm" icon={Trash2} loading={remove.isPending && remove.variables === s.code} onClick={async () => {
                  try {
                    await remove.mutateAsync(s.code);
                    toast.push('Spécialité supprimée.', 'ok');
                  } catch (err) {
                    toast.push(err instanceof ApiError ? err.message : 'Suppression impossible.', 'bad');
                  }
                }}>Supprimer</Button>
              </div>
            ))}
          </div>
        </Card>
        <Card className="card-pad">
          <h3 style={{ fontSize: 16, marginBottom: 12 }}>Ajouter une spécialité</h3>
          <form className="stack" onSubmit={async (e) => {
            e.preventDefault();
            setError('');
            try {
              await create.mutateAsync({ code, name });
              toast.push('Spécialité ajoutée.', 'ok');
              setCode('');
              setName('');
            } catch (err) {
              setError(err instanceof ApiError ? err.message : 'Ajout impossible.');
            }
          }}>
            <Field label="Code" hint="Majuscules, ex. OPHTHALMOLOGY."><Input value={code} onChange={(e) => setCode(e.target.value.toUpperCase())} placeholder="OPHTHALMOLOGY" /></Field>
            <Field label="Nom"><Input value={name} onChange={(e) => setName(e.target.value)} placeholder="Ophtalmologie" /></Field>
            {error ? <Alert variant="danger">{error}</Alert> : null}
            <div><Button type="submit" icon={Plus} loading={create.isPending} disabled={!code.trim() || name.trim().length < 2}>Ajouter</Button></div>
          </form>
        </Card>
      </div>
    </div>
  );
}
