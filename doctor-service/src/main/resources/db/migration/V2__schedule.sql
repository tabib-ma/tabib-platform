-- doctor-service : horaires hebdomadaires et absences des medecins.

create table weekly_slots (
  id          uuid        primary key,
  doctor_id   uuid        not null references doctor_profiles (id) on delete cascade,
  day_of_week varchar(10) not null,
  start_time  time        not null,
  end_time    time        not null
);

create table doctor_absences (
  id        uuid        primary key,
  doctor_id uuid        not null references doctor_profiles (id) on delete cascade,
  from_at   timestamptz not null,
  to_at     timestamptz not null,
  reason    text
);

create index idx_weekly_slots_doctor on weekly_slots (doctor_id);
create index idx_doctor_absences_doctor on doctor_absences (doctor_id);

-- Horaires de demonstration : lundi a vendredi, 09:00-12:00 et 14:00-17:00.
insert into weekly_slots (id, doctor_id, day_of_week, start_time, end_time)
select gen_random_uuid(), d.id, day, h.start_time, h.end_time
from (values
  ('11111111-1111-1111-1111-111111111111'::uuid),
  ('22222222-2222-2222-2222-222222222222'::uuid),
  ('33333333-3333-3333-3333-333333333333'::uuid)) as d(id)
cross join (values ('MONDAY'), ('TUESDAY'), ('WEDNESDAY'), ('THURSDAY'), ('FRIDAY')) as w(day)
cross join (values (time '09:00', time '12:00'), (time '14:00', time '17:00')) as h(start_time, end_time);
