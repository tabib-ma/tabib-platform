import { Link } from 'react-router';
import {
  CalendarCheck,
  MessageSquare,
  ShieldCheck,
  Stethoscope,
  Video,
} from 'lucide-react';
import { homeForRole, useAuth } from '../features/auth';
import { Card } from '../shared/ui';

const STEPS = [
  { icon: MessageSquare, title: 'Décrivez votre besoin', text: "L'assistant vous oriente vers la bonne spécialité, sans poser de diagnostic." },
  { icon: CalendarCheck, title: 'Choisissez un créneau', text: 'Parcourez des médecins vérifiés et réservez en quelques secondes.' },
  { icon: Video, title: 'Consultez en vidéo', text: 'Rejoignez votre téléconsultation depuis le navigateur, sans installation.' },
];

const TRUST = [
  { icon: ShieldCheck, title: 'Médecins vérifiés', text: 'Chaque praticien est validé par notre équipe avant sa mise en ligne.' },
  { icon: Stethoscope, title: 'Confidentialité', text: 'Le motif de consultation reste privé et ne circule jamais dans les notifications.' },
];

export function LandingPage() {
  const { user } = useAuth();
  return (
    <div className="landing">
      <section className="landing-hero">
        <div className="stack" style={{ maxWidth: 560 }}>
          <span className="badge badge-accent" style={{ alignSelf: 'flex-start' }}>Téléconsultation au Maroc</span>
          <h1>Votre médecin, en ligne, en quelques minutes</h1>
          <p className="lead">
            Tabib vous oriente, vous met en relation avec des médecins vérifiés et ouvre la
            téléconsultation vidéo, le tout au même endroit.
          </p>
          <div className="row-wrap">
            {user ? (
              <Link to={homeForRole(user.roles)} className="btn btn-primary btn-lg">Mon espace</Link>
            ) : (
              <>
                <Link to="/inscription" className="btn btn-primary btn-lg">Créer un compte</Link>
                <Link to="/connexion" className="btn btn-soft btn-lg">J'ai déjà un compte</Link>
              </>
            )}
          </div>
        </div>
        <div className="landing-hero-card">
          <Card className="card-pad">
            <div className="stack">
              <div className="row">
                <span className="brand-mark"><Stethoscope size={20} /></span>
                <div>
                  <div style={{ fontWeight: 700 }}>Prochaine consultation</div>
                  <div className="muted" style={{ fontSize: 13 }}>Médecine générale</div>
                </div>
              </div>
              <div className="divider" />
              <div className="spread">
                <span className="muted">Aujourd'hui</span>
                <span className="badge badge-primary">Confirmé</span>
              </div>
              <div className="slots">
                <span className="slot selected">14:30</span>
                <span className="slot">15:00</span>
                <span className="slot">15:30</span>
              </div>
            </div>
          </Card>
        </div>
      </section>

      <section className="stack" style={{ marginTop: 48 }}>
        <h2 className="section-title">Comment ça marche</h2>
        <div className="grid grid-3">
          {STEPS.map((s, i) => (
            <Card key={s.title} className="card-pad">
              <div className="stack">
                <span className="step-num">{i + 1}</span>
                <span className="avatar" style={{ background: 'var(--primary-050)' }}>
                  <s.icon size={20} color="var(--primary-700)" />
                </span>
                <h3 style={{ fontSize: 17 }}>{s.title}</h3>
                <p className="muted" style={{ fontSize: 14 }}>{s.text}</p>
              </div>
            </Card>
          ))}
        </div>
      </section>

      <section className="stack" style={{ marginTop: 48 }}>
        <div className="grid grid-2">
          {TRUST.map((t) => (
            <Card key={t.title} className="card-pad">
              <div className="row" style={{ alignItems: 'flex-start' }}>
                <span className="avatar" style={{ background: 'var(--accent-050)' }}>
                  <t.icon size={20} color="var(--accent-700)" />
                </span>
                <div>
                  <h3 style={{ fontSize: 16 }}>{t.title}</h3>
                  <p className="muted" style={{ fontSize: 14, marginTop: 4 }}>{t.text}</p>
                </div>
              </div>
            </Card>
          ))}
        </div>
      </section>

      {user ? null : <section className="landing-cta">
        <div className="stack" style={{ alignItems: 'center', textAlign: 'center' }}>
          <h2>Prêt à consulter autrement ?</h2>
          <p className="muted">Créez votre compte gratuitement et prenez votre premier rendez-vous.</p>
          <Link to="/inscription" className="btn btn-primary btn-lg">Commencer maintenant</Link>
        </div>
      </section>}
    </div>
  );
}
