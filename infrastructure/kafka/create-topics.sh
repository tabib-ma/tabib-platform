#!/usr/bin/env bash
# Topics de la plateforme (ADR-06, ADR-28). Clé = identifiant de l'entité.
set -euo pipefail
K=/opt/kafka/bin/kafka-topics.sh
B=kafka:9092
until $K --bootstrap-server $B --list >/dev/null 2>&1; do sleep 2; done
for t in user-events doctor-events appointment-events; do
  $K --bootstrap-server $B --create --if-not-exists --topic $t --partitions 3 --replication-factor 1
  $K --bootstrap-server $B --create --if-not-exists --topic $t.dlq --partitions 1 --replication-factor 1
done
$K --bootstrap-server $B --create --if-not-exists --topic doctor-schedules --partitions 3 \
  --replication-factor 1 --config cleanup.policy=compact
echo "Topics créés."

