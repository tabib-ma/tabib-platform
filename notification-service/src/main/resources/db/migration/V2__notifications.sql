-- Annuaire alimenté par user-events et trace des emails. Jamais de motif de consultation.
CREATE TABLE recipients (
  user_id      uuid PRIMARY KEY,
  display_name varchar(160) NOT NULL,
  email        varchar(254) NOT NULL,
  active       boolean NOT NULL
);

CREATE TABLE notifications (
  id           uuid PRIMARY KEY,
  event_id     uuid NOT NULL,
  recipient_id uuid NOT NULL CONSTRAINT fk_notifications_recipient REFERENCES recipients (user_id),
  template     varchar(40) NOT NULL,
  status       varchar(16) NOT NULL CONSTRAINT ck_notifications_status
                 CHECK (status IN ('PENDING', 'SENT', 'FAILED')),
  attempts     integer NOT NULL,
  sent_at      timestamptz,
  last_error   varchar(60),
  created_at   timestamptz NOT NULL DEFAULT now(),
  CONSTRAINT uq_notifications_event_recipient UNIQUE (event_id, recipient_id)
);
