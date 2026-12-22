import type {
  ButtonHTMLAttributes,
  CSSProperties,
  InputHTMLAttributes,
  ReactNode,
  SelectHTMLAttributes,
  TextareaHTMLAttributes,
} from 'react';
import {
  AlertTriangle,
  CheckCircle2,
  Info,
  XCircle,
  type LucideIcon,
} from 'lucide-react';
import { cn, initials } from '../lib';
import type { AppointmentStatus } from '../api/types';

type ButtonVariant = 'primary' | 'accent' | 'ghost' | 'soft' | 'danger' | 'danger-soft' | 'link';

export function Button({
  variant = 'primary',
  size,
  loading,
  icon: Icon,
  block,
  children,
  className,
  disabled,
  ...rest
}: ButtonHTMLAttributes<HTMLButtonElement> & {
  variant?: ButtonVariant;
  size?: 'sm' | 'lg';
  loading?: boolean;
  icon?: LucideIcon;
  block?: boolean;
}) {
  return (
    <button
      className={cn(
        'btn',
        `btn-${variant}`,
        size === 'sm' && 'btn-sm',
        size === 'lg' && 'btn-lg',
        block && 'btn-block',
        className,
      )}
      disabled={disabled || loading}
      {...rest}
    >
      {loading ? <span className="spinner" style={{ width: 16, height: 16 }} /> : Icon ? <Icon size={17} /> : null}
      {children}
    </button>
  );
}

export function Card({
  className,
  style,
  children,
}: {
  className?: string;
  style?: CSSProperties;
  children: ReactNode;
}) {
  return <div className={cn('card', className)} style={style}>{children}</div>;
}

export function Field({
  label,
  hint,
  error,
  children,
}: {
  label?: string;
  hint?: string;
  error?: string;
  children: ReactNode;
}) {
  return (
    <div className="field">
      {label ? <label>{label}</label> : null}
      {children}
      {error ? <span className="err">{error}</span> : hint ? <span className="hint">{hint}</span> : null}
    </div>
  );
}

export function Input(props: InputHTMLAttributes<HTMLInputElement>) {
  return <input className={cn('input', props.className)} {...props} />;
}

export function Select(props: SelectHTMLAttributes<HTMLSelectElement>) {
  return <select className={cn('select', props.className)} {...props} />;
}

export function Textarea(props: TextareaHTMLAttributes<HTMLTextAreaElement>) {
  return <textarea className={cn('textarea', props.className)} {...props} />;
}

type BadgeVariant = 'neutral' | 'primary' | 'accent' | 'danger' | 'warn';

export function Badge({ variant = 'neutral', children }: { variant?: BadgeVariant; children: ReactNode }) {
  return <span className={cn('badge', variant !== 'neutral' && `badge-${variant}`)}>{children}</span>;
}

const STATUS_MAP: Record<AppointmentStatus, { label: string; variant: BadgeVariant }> = {
  PENDING: { label: 'En attente', variant: 'warn' },
  CONFIRMED: { label: 'Confirmé', variant: 'primary' },
  REJECTED: { label: 'Refusé', variant: 'danger' },
  CANCELLED: { label: 'Annulé', variant: 'neutral' },
  IN_PROGRESS: { label: 'En cours', variant: 'accent' },
  COMPLETED: { label: 'Terminé', variant: 'accent' },
  NO_SHOW: { label: 'Absence', variant: 'danger' },
};

export function StatusBadge({ status }: { status: AppointmentStatus }) {
  const s = STATUS_MAP[status];
  return <Badge variant={s.variant}>{s.label}</Badge>;
}

export function Avatar({ name, large }: { name: string; large?: boolean }) {
  return <span className={cn('avatar', large && 'avatar-lg')}>{initials(name)}</span>;
}

export function Spinner() {
  return (
    <div className="center-pad">
      <span className="spinner" />
    </div>
  );
}

const ALERT_ICON: Record<string, LucideIcon> = {
  info: Info,
  success: CheckCircle2,
  warn: AlertTriangle,
  danger: XCircle,
};

export function Alert({
  variant = 'info',
  title,
  children,
}: {
  variant?: 'info' | 'success' | 'warn' | 'danger';
  title?: string;
  children?: ReactNode;
}) {
  const Icon = ALERT_ICON[variant] ?? Info;
  return (
    <div className={cn('alert', `alert-${variant}`)}>
      <Icon className="alert-ic" size={20} />
      <div>
        {title ? <strong>{title}</strong> : null}
        {children ? <span>{children}</span> : null}
      </div>
    </div>
  );
}

export function EmptyState({
  icon: Icon,
  title,
  hint,
  action,
}: {
  icon: LucideIcon;
  title: string;
  hint?: string;
  action?: ReactNode;
}) {
  return (
    <div className="empty">
      <Icon className="empty-ic" size={40} />
      <h3>{title}</h3>
      {hint ? <p className="muted" style={{ marginTop: 6 }}>{hint}</p> : null}
      {action ? <div style={{ marginTop: 16 }}>{action}</div> : null}
    </div>
  );
}

export function PageHeader({
  title,
  subtitle,
  actions,
}: {
  title: string;
  subtitle?: string;
  actions?: ReactNode;
}) {
  return (
    <div className="page-head">
      <div>
        <h1>{title}</h1>
        {subtitle ? <div className="sub">{subtitle}</div> : null}
      </div>
      {actions ? <div className="row">{actions}</div> : null}
    </div>
  );
}

export function Stat({ label, value, icon: Icon }: { label: string; value: ReactNode; icon?: LucideIcon }) {
  return (
    <Card className="stat">
      <div className="spread">
        <div>
          <div className="stat-val">{value}</div>
          <div className="stat-lbl">{label}</div>
        </div>
        {Icon ? (
          <span className="avatar" style={{ background: 'var(--primary-050)' }}>
            <Icon size={20} color="var(--primary-700)" />
          </span>
        ) : null}
      </div>
    </Card>
  );
}
