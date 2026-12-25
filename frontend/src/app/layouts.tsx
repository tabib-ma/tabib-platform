import type { ReactNode } from 'react';
import { NavLink, Outlet, useNavigate } from 'react-router';
import {
  BarChart,
  CalendarMonth,
  ExitToApp,
  Home,
  Inbox,
  LocalOffer,
  PeopleOutline,
  PersonOutline,
  QuestionAnswer,
  Search,
  Stethoscope,
  Verified,
  type IconType,
} from '../shared/ui/icons';
import { homeForRole, useAuth } from '../features/auth';
import { fullName } from '../shared/lib';
import { Avatar } from '../shared/ui';

interface NavItem {
  to: string;
  label: string;
  icon: IconType;
  end?: boolean;
}

function Brand() {
  return (
    <NavLink to="/" className="brand" aria-label="tabib, accueil">
      <img src="/tabib-logo.png" alt="tabib" className="brand-logo" />
    </NavLink>
  );
}

function UserMenu() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  if (!user) return null;
  const name = fullName(user.firstName, user.lastName);
  return (
    <div className="row" style={{ marginLeft: 'auto' }}>
      <div className="row" style={{ gap: 10 }}>
        <Avatar name={name} />
        <div className="user-id" style={{ lineHeight: 1.2 }}>
          <div style={{ fontWeight: 700, fontSize: 14 }}>{name}</div>
          <div className="muted" style={{ fontSize: 12.5 }}>{user.email}</div>
        </div>
      </div>
      <button
        className="btn btn-ghost btn-sm"
        onClick={async () => {
          await logout();
          navigate('/connexion');
        }}
      >
        <ExitToApp size={20} color="var(--danger)" /> Déconnexion
      </button>
    </div>
  );
}

const PATIENT_NAV: NavItem[] = [
  { to: '/app', label: 'Accueil', icon: Home, end: true },
  { to: '/app/assistant', label: 'Assistant', icon: QuestionAnswer },
  { to: '/app/medecins', label: 'Médecins', icon: Search },
  { to: '/app/rendez-vous', label: 'Mes rendez-vous', icon: Stethoscope },
];

export function PatientLayout() {
  return (
    <div className="app-shell">
      <header className="topbar">
        <div className="container">
          <Brand />
          <nav className="topnav topnav-main">
            {PATIENT_NAV.map((n) => (
              <NavLink key={n.to} to={n.to} end={n.end}>
                <n.icon size={20} /> {n.label}
              </NavLink>
            ))}
          </nav>
          <UserMenu />
        </div>
      </header>
      <main className="main-area">
        <div className="container">
          <Outlet />
        </div>
      </main>
    </div>
  );
}

function WorkspaceLayout({ title, items }: { title: string; items: NavItem[] }) {
  return (
    <div className="app-shell">
      <header className="topbar">
        <div className="container">
          <Brand />
          <span className="badge badge-primary" style={{ marginLeft: 8 }}>{title}</span>
          <UserMenu />
        </div>
      </header>
      <main>
        <div className="container">
          <div className="workspace">
            <aside className="sidebar">
              <div className="side-title">{title}</div>
              <nav className="sidenav">
                {items.map((n) => (
                  <NavLink key={n.to} to={n.to} end={n.end}>
                    <n.icon size={22} /> {n.label}
                  </NavLink>
                ))}
              </nav>
            </aside>
            <div>
              <Outlet />
            </div>
          </div>
        </div>
      </main>
    </div>
  );
}

const DOCTOR_NAV: NavItem[] = [
  { to: '/medecin', label: 'Demandes', icon: Inbox, end: true },
  { to: '/medecin/agenda', label: 'Agenda', icon: CalendarMonth },
  { to: '/medecin/profil', label: 'Mon profil', icon: PersonOutline },
];

export function DoctorLayout() {
  return <WorkspaceLayout title="Espace médecin" items={DOCTOR_NAV} />;
}

const ADMIN_NAV: NavItem[] = [
  { to: '/admin', label: 'Indicateurs', icon: BarChart, end: true },
  { to: '/admin/verification', label: 'Vérification', icon: Verified },
  { to: '/admin/comptes', label: 'Comptes', icon: PeopleOutline },
  { to: '/admin/specialites', label: 'Spécialités', icon: LocalOffer },
];

export function AdminLayout() {
  return <WorkspaceLayout title="Espace admin" items={ADMIN_NAV} />;
}

export function PublicLayout({ children }: { children?: ReactNode }) {
  const { user, restoring } = useAuth();
  return (
    <div className="app-shell">
      <header className="topbar">
        <div className="container">
          <Brand />
          {user ? (
            <>
              <nav className="topnav topnav-main">
                <NavLink to={homeForRole(user.roles)}>Mon espace</NavLink>
              </nav>
              <UserMenu />
            </>
          ) : restoring ? null : (
            <nav className="topnav" style={{ marginLeft: 'auto' }}>
              <NavLink to="/connexion">Connexion</NavLink>
              <NavLink to="/inscription" className="btn btn-primary btn-sm" style={{ color: '#fff' }}>
                Créer un compte
              </NavLink>
            </nav>
          )}
        </div>
      </header>
      <main className="main-area">
        <div className="container">{children ?? <Outlet />}</div>
      </main>
    </div>
  );
}
