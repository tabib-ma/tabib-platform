-- auth-service : codes de secours MFA (stockes en BCrypt, usage unique).
create table mfa_recovery_codes (
    id uuid primary key,
    user_id uuid not null references users (id) on delete cascade,
    code_hash varchar(72) not null,
    used boolean not null default false,
    created_at timestamptz not null default now()
);

create index idx_mfa_recovery_user on mfa_recovery_codes (user_id);
