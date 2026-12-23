-- doctor-service : schema initial (specialites, fiches medecins) + donnees de demarrage.
-- ddl-auto=validate : les entites JPA doivent correspondre a ce schema.

create table specialties (
  code   varchar(60) primary key,
  name   varchar(80) not null unique,
  active boolean     not null default true
);

create table doctor_profiles (
  id                    uuid         primary key,
  display_name          varchar(120) not null,
  bio                   text,
  license_number        varchar(30)  not null,
  consultation_mode     varchar(16)  not null,
  slot_duration_minutes integer      not null,
  timezone              varchar(64)  not null,
  verification_status   varchar(20)  not null,
  version               bigint       not null default 0
);

create table doctor_specialties (
  doctor_id      uuid        not null references doctor_profiles (id) on delete cascade,
  specialty_code varchar(60) not null references specialties (code),
  primary key (doctor_id, specialty_code)
);

create index idx_doctor_profiles_status on doctor_profiles (verification_status);

-- Referentiel de specialites de depart.
insert into specialties (code, name, active) values
  ('GENERAL_MEDICINE', 'Medecine generale', true),
  ('CARDIOLOGY', 'Cardiologie', true),
  ('DERMATOLOGY', 'Dermatologie', true),
  ('PEDIATRICS', 'Pediatrie', true),
  ('GYNECOLOGY', 'Gynecologie', true),
  ('PSYCHIATRY', 'Psychiatrie', true),
  ('OPHTHALMOLOGY', 'Ophtalmologie', true);

-- Medecins VERIFIED de demonstration.
insert into doctor_profiles
  (id, display_name, bio, license_number, consultation_mode, slot_duration_minutes, timezone, verification_status, version)
values
  ('11111111-1111-1111-1111-111111111111', 'Dr Amina Benali',
   'Cardiologue, 12 ans d experience.', 'LIC-0001', 'BOTH', 30, 'Africa/Casablanca', 'VERIFIED', 0),
  ('22222222-2222-2222-2222-222222222222', 'Dr Youssef El Amrani',
   'Medecin generaliste, consultations video.', 'LIC-0002', 'VIDEO', 20, 'Africa/Casablanca', 'VERIFIED', 0),
  ('33333333-3333-3333-3333-333333333333', 'Dr Salma Tazi',
   'Dermatologue, suivi des maladies de la peau.', 'LIC-0003', 'IN_PERSON', 30, 'Africa/Casablanca', 'VERIFIED', 0);

insert into doctor_specialties (doctor_id, specialty_code) values
  ('11111111-1111-1111-1111-111111111111', 'CARDIOLOGY'),
  ('22222222-2222-2222-2222-222222222222', 'GENERAL_MEDICINE'),
  ('33333333-3333-3333-3333-333333333333', 'DERMATOLOGY');
