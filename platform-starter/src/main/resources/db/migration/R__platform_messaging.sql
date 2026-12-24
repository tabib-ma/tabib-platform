-- Tables techniques du starter (ADR-08, ADR-09), créées dans la base de chaque service.
-- Migration répétable : aucun conflit avec les versions V1, V2… du service. Elle passe après elles
-- et doit rester rejouable (IF NOT EXISTS).
CREATE TABLE IF NOT EXISTS outbox (
  id          uuid PRIMARY KEY,
  seq         bigint GENERATED ALWAYS AS IDENTITY,
  topic       varchar(100) NOT NULL,
  message_key varchar(200) NOT NULL,
  payload     text NOT NULL,
  created_at  timestamptz NOT NULL,
  sent_at     timestamptz
);
CREATE INDEX IF NOT EXISTS idx_outbox_pending ON outbox (seq) WHERE sent_at IS NULL;

CREATE TABLE IF NOT EXISTS processed_events (
  event_id     uuid PRIMARY KEY,
  processed_at timestamptz NOT NULL DEFAULT now()
);
