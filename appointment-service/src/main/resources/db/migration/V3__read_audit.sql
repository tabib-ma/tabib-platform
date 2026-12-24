-- appointment-service : journal d'audit des lectures de rendez-vous (donnee de sante).
-- Trace qui a consulte quel rendez-vous (detail) ou sa liste, et quand.
create table appointment_read_audit (
    id uuid primary key,
    actor_id uuid not null,
    appointment_id uuid,
    action varchar(16) not null,
    as_admin boolean not null default false,
    read_at timestamptz not null default now()
);

create index idx_read_audit_actor on appointment_read_audit (actor_id, read_at);
create index idx_read_audit_appointment on appointment_read_audit (appointment_id);
