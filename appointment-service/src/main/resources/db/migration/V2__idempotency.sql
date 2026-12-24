-- appointment-service : clés d'idempotence de la réservation (ADR-13).
-- Même clé et même corps : le rendez-vous déjà créé est rendu, sans doublon.
-- Le corps n'est pas copié ici : il contient le motif, qui est une donnée de santé.
create table idempotency_keys (
    patient_id uuid not null,
    idempotency_key uuid not null,
    appointment_id uuid not null,
    created_at timestamptz not null default now(),
    primary key (patient_id, idempotency_key)
);
