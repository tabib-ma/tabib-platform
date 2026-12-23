-- auth-service : schema initial (comptes, roles, sessions, cles de signature).
-- ddl-auto=validate : ce schema fait foi, les entites JPA doivent y correspondre.

create table users (
  id             uuid         primary key,
  email          varchar(254) not null unique,
  password_hash  varchar(100) not null,
  first_name     varchar(80)  not null,
  last_name      varchar(80)  not null,
  phone_encrypted text,
  status         varchar(16)  not null,
  mfa_enabled    boolean      not null default false,
  mfa_secret     text,
  created_at     timestamptz  not null default now()
);

create table user_roles (
  user_id uuid        not null references users (id) on delete cascade,
  role    varchar(16) not null,
  primary key (user_id, role)
);

-- Rotation des refresh tokens : une famille par connexion, reutilisation = revocation de la famille.
create table refresh_tokens (
  id          uuid        primary key,
  user_id     uuid        not null references users (id) on delete cascade,
  family_id   uuid        not null,
  token_hash  varchar(64) not null unique,
  expires_at  timestamptz not null,
  revoked     boolean     not null default false,
  replaced_by uuid,
  created_at  timestamptz not null default now()
);

create index idx_refresh_tokens_family on refresh_tokens (family_id);
create index idx_refresh_tokens_user on refresh_tokens (user_id);

-- Tentatives de connexion : 5 echecs en 15 min = compte verrouille 15 min.
create table login_attempts (
  id         uuid         primary key,
  email      varchar(254) not null,
  successful boolean      not null,
  created_at timestamptz  not null default now()
);

create index idx_login_attempts_email_time on login_attempts (email, created_at);

-- Cles RSA de signature des JWT ; une ACTIVE, les anciennes VERIFY_ONLY pour la rotation.
create table signing_keys (
  kid          varchar(64) primary key,
  public_pem   text        not null,
  private_pem  text        not null,
  status       varchar(16) not null,
  created_at   timestamptz not null default now()
);
