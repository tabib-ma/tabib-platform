-- appointment-service : cles d'idempotence pour la reservation de rendez-vous.
-- Une meme cle, reservee une premiere fois, fait rejeter tout rejeu (409) sans doublon.
create table idempotency_keys (
    idempotency_key varchar(200) primary key,
    owner_id uuid not null,
    created_at timestamptz not null default now()
);

create index idx_idempotency_keys_owner on idempotency_keys (owner_id);
