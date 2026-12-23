-- appointment-service : table des rendez-vous.
create table appointments (
    id uuid primary key,
    patient_id uuid not null,
    doctor_id uuid not null,
    start_at timestamptz not null,
    end_at timestamptz not null,
    status varchar(16) not null,
    reason text,
    cancel_reason text,
    reminder_sent_at timestamptz,
    consultation_room varchar(120),
    consultation_started_at timestamptz,
    consultation_ended_at timestamptz,
    created_at timestamptz not null default now()
);

create index idx_appointments_patient on appointments (patient_id);
create index idx_appointments_doctor on appointments (doctor_id);
create index idx_appointments_doctor_start on appointments (doctor_id, start_at);
create index idx_appointments_status on appointments (status);
