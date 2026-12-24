/* eslint-disable react-refresh/only-export-components -- hook/util co-localisé avec des composants */
import { useState, type FormEvent, type ReactNode } from 'react';
import { Link, useLocation, useNavigate } from 'react-router';
import { CalendarCheck, ShieldCheck, Stethoscope, Video } from 'lucide-react';
import { ApiError } from '../../shared/api';
import type { Role } from '../../shared/api/types';
import { Alert, Button, Card, Field, Input, Select } from '../../shared/ui';
import { useAuth } from './AuthProvider';

export function homeForRole(roles: Role[]): string {
  if (roles.includes('ADMIN')) return '/admin';
  if (roles.includes('DOCTOR')) return '/medecin';
  return '/app';
}

function messageOf(err: unknown, fallback: string): string {
  return err instanceof ApiError ? err.message : fallback;
}

function Aside() {
  const points = [
    { icon: Stethoscope, text: 'Des médecins vérifiés, orientés selon votre besoin.' },
    { icon: CalendarCheck, text: 'Un créneau réservé en quelques secondes.' },
    { icon: Video, text: 'La téléconsultation depuis chez vous, en toute simplicité.' },
    { icon: ShieldCheck, text: 'Vos échanges et vos données restent protégés.' },
  ];
  return (
    <div className="auth-aside">
      <div className="brand" style={{ color: '#fff' }}>
        <span className="brand-chip">
          <img src="/tabib-icon.png" alt="" />
        </span>
        tabib
      </div>
      <h2 style={{ marginTop: 'auto' }}>La téléconsultation médicale, claire et rapide.</h2>
      <div className="points">
        {points.map((p) => (
          <div className="point" key={p.text}>
            <span className="pic">
              <p.icon size={18} />
            </span>
            <span>{p.text}</span>
          </div>
        ))}
      </div>
      <div style={{ marginTop: 'auto', opacity: 0.8, fontSize: 14 }}>Plateforme tabib.</div>
    </div>
  );
}

function AuthShell({ children }: { children: ReactNode }) {
  return (
    <div className="auth-wrap">
      <Aside />
      <div className="auth-main">
        <img src="/tabib-logo.png" alt="tabib" className="auth-logo" />
        {children}
      </div>
    </div>
  );
}

const DEMO = [
  { label: 'Patient', email: 'patient@tabib.ma' },
  { label: 'Médecin', email: 'medecin@tabib.ma' },
  { label: 'Admin', email: 'admin@tabib.ma' },
];

export function LoginPage() {
  const { login } = useAuth();
  const navigate = useNavigate();
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  async function submit(e: FormEvent) {
    e.preventDefault();
    setError('');
    setBusy(true);
    try {
      const outcome = await login({ email, password });
      if ('mfaToken' in outcome) {
        navigate('/mfa', { state: { mfaToken: outcome.mfaToken } });
        return;
      }
      navigate(homeForRole(outcome.user.roles));
    } catch (err) {
      setError(messageOf(err, 'Connexion impossible pour le moment.'));
    } finally {
      setBusy(false);
    }
  }

  return (
    <AuthShell>
      <Card className="auth-card card-pad">
        <div className="stack">
          <div>
            <h1 style={{ fontSize: 24 }}>Connexion</h1>
            <p className="muted" style={{ marginTop: 4 }}>Accédez à votre espace tabib.</p>
          </div>
          {error ? <Alert variant="danger">{error}</Alert> : null}
          <form className="stack" onSubmit={submit}>
            <Field label="Email">
              <Input type="email" value={email} required autoComplete="email" onChange={(e) => setEmail(e.target.value)} placeholder="vous@exemple.ma" />
            </Field>
            <Field label="Mot de passe">
              <Input type="password" value={password} required autoComplete="current-password" onChange={(e) => setPassword(e.target.value)} placeholder="Votre mot de passe" />
            </Field>
            <Button type="submit" size="lg" block loading={busy}>Se connecter</Button>
          </form>
          <div className="divider" />
          <div>
            <p className="muted" style={{ fontSize: 13, marginBottom: 8 }}>Comptes de démonstration (mot de passe demo1234) :</p>
            <div className="row-wrap">
              {DEMO.map((d) => (
                <Button key={d.email} variant="soft" size="sm" onClick={() => { setEmail(d.email); setPassword('demo1234'); }}>
                  {d.label}
                </Button>
              ))}
            </div>
          </div>
          <p className="center muted" style={{ fontSize: 14 }}>
            Pas encore de compte ? <Link to="/inscription">Créer un compte</Link>
          </p>
        </div>
      </Card>
    </AuthShell>
  );
}

export function MfaVerifyPage() {
  const { completeMfa } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const mfaToken = (location.state as { mfaToken?: string } | null)?.mfaToken ?? '';
  const [code, setCode] = useState('');
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  async function submit(e: FormEvent) {
    e.preventDefault();
    setError('');
    setBusy(true);
    try {
      const profile = await completeMfa(mfaToken, code);
      navigate(homeForRole(profile.roles));
    } catch (err) {
      setError(messageOf(err, 'Code incorrect.'));
    } finally {
      setBusy(false);
    }
  }

  return (
    <AuthShell>
      <Card className="auth-card card-pad">
        <div className="stack">
          <div>
            <h1 style={{ fontSize: 24 }}>Vérification en deux étapes</h1>
            <p className="muted" style={{ marginTop: 4 }}>Saisissez le code à six chiffres de votre application.</p>
          </div>
          {!mfaToken ? <Alert variant="warn">Session expirée. Reconnectez vous.</Alert> : null}
          {error ? <Alert variant="danger">{error}</Alert> : null}
          <form className="stack" onSubmit={submit}>
            <Field label="Code de vérification">
              <Input value={code} inputMode="numeric" maxLength={6} required onChange={(e) => setCode(e.target.value.replace(/\D/g, ''))} placeholder="123456" />
            </Field>
            <Button type="submit" size="lg" block loading={busy} disabled={!mfaToken || code.length !== 6}>Valider</Button>
          </form>
          <p className="center muted" style={{ fontSize: 14 }}>
            <Link to="/connexion">Revenir à la connexion</Link>
          </p>
        </div>
      </Card>
    </AuthShell>
  );
}

export function RegisterPage() {
  const { register } = useAuth();
  const navigate = useNavigate();
  const [firstName, setFirstName] = useState('');
  const [lastName, setLastName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [role, setRole] = useState<'PATIENT' | 'DOCTOR'>('PATIENT');
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  async function submit(e: FormEvent) {
    e.preventDefault();
    setError('');
    setBusy(true);
    try {
      const outcome = await register({ firstName, lastName, email, password, role });
      if ('mfaToken' in outcome) {
        navigate('/mfa', { state: { mfaToken: outcome.mfaToken } });
        return;
      }
      navigate(homeForRole(outcome.user.roles));
    } catch (err) {
      setError(messageOf(err, 'Inscription impossible pour le moment.'));
    } finally {
      setBusy(false);
    }
  }

  return (
    <AuthShell>
      <Card className="auth-card card-pad">
        <div className="stack">
          <div>
            <h1 style={{ fontSize: 24 }}>Créer un compte</h1>
            <p className="muted" style={{ marginTop: 4 }}>Quelques informations suffisent.</p>
          </div>
          {error ? <Alert variant="danger">{error}</Alert> : null}
          <form className="stack" onSubmit={submit}>
            <div className="grid grid-2">
              <Field label="Prénom">
                <Input value={firstName} required onChange={(e) => setFirstName(e.target.value)} />
              </Field>
              <Field label="Nom">
                <Input value={lastName} required onChange={(e) => setLastName(e.target.value)} />
              </Field>
            </div>
            <Field label="Email">
              <Input type="email" value={email} required autoComplete="email" onChange={(e) => setEmail(e.target.value)} placeholder="vous@exemple.ma" />
            </Field>
            <Field label="Mot de passe" hint="Au moins douze caractères.">
              <Input type="password" value={password} required minLength={12} autoComplete="new-password" onChange={(e) => setPassword(e.target.value)} />
            </Field>
            <Field label="Je suis">
              <Select value={role} onChange={(e) => setRole(e.target.value as 'PATIENT' | 'DOCTOR')}>
                <option value="PATIENT">Un patient</option>
                <option value="DOCTOR">Un médecin</option>
              </Select>
            </Field>
            <Button type="submit" size="lg" block loading={busy}>Créer mon compte</Button>
          </form>
          <p className="center muted" style={{ fontSize: 14 }}>
            Déjà inscrit ? <Link to="/connexion">Se connecter</Link>
          </p>
        </div>
      </Card>
    </AuthShell>
  );
}
