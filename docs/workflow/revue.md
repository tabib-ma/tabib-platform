# Grille de revue

La même grille sert à l'Agent Revue et à la revue humaine. Chaque constat cite sa source
(fiche, contrat, fiche de conception, ADR, `CONTRIBUTING.md`, `AGENTS.md`). Sans source, ce n'est
qu'une préférence : elle ne bloque pas.

## Gravités

| Gravité | Sens | Effet |
| --- | --- | --- |
| **BLOQUANT** | Contrat violé, test verrouillé contourné, faille de sécurité, donnée de santé exposée, perte ou doublon possible de données, règle d'architecture violée. | La PR ne fusionne pas. |
| **MAJEUR** | Critère d'acceptation mal prouvé, cas d'erreur manquant, nommage ou pattern de la conception non suivi, test fragile. | À corriger avant fusion, sauf accord écrit d'Oumar. |
| **MINEUR** | Lisibilité, commentaire, petite duplication. | Peut attendre une autre PR. |

## 1. Périmètre et traçabilité

- [ ] Le diff ne touche que les dossiers autorisés par la fiche.
- [ ] Aucun test existant ni contrat modifié après le verrou (CI « Niveau de rigueur et verrou »).
- [ ] Chaque critère d'acceptation a un test nommé dans le rapport, et ce test prouve vraiment le critère.
- [ ] Le rapport de l'Agent Dev est complet ; ses « écarts » et « non fait » sont acceptables.

## 2. Contrats

- [ ] Chaque DTO, endpoint, événement et code d'erreur cite son contrat en Javadoc.
- [ ] Les champs, types, formats, valeurs d'énumération et champs obligatoires correspondent au schéma.
- [ ] Les statuts HTTP et codes d'erreur sont ceux du catalogue `contracts/errors/`.
- [ ] Un test de conformité valide chaque DTO et événement contre son schéma ; les contre-exemples sont refusés.
- [ ] Les en-têtes communs sont respectés : `X-Correlation-Id`, `Idempotency-Key`, `Retry-After`.
- [ ] Un événement passe par `EventEnvelope` et l'outbox, avec le bon `eventVersion`.

## 3. Architecture et conception

- [ ] Packages, noms et patterns de `docs/design/<service>.md`.
- [ ] Sens des dépendances respecté (ArchUnit vert) ; `domain` sans framework.
- [ ] DTO en records ; aucune entité JPA hors de la persistance ; mappers à la frontière.
- [ ] Une exception par service avec son `ErrorCode` ; pas d'exception générique levée.
- [ ] Pas de `Instant.now()` dans le domaine ; temps injecté.
- [ ] Un handler par commande ; pas de logique métier dans un contrôleur ou un adaptateur.
- [ ] Aucun appel REST synchrone nouveau entre services sans ADR.

## 4. Données et cohérence

- [ ] Migration Flyway présente et cohérente avec les entités ; contraintes et index nommés (`uq_`, `idx_`…).
- [ ] Écriture métier et outbox dans la même transaction.
- [ ] Consommateur idempotent (événement rejoué = aucun effet) ; erreur définitive vers la DLQ.
- [ ] Concurrence traitée là où la fiche l'exige (contrainte unique, verrou optimiste).

## 5. Sécurité (obligatoire en N3)

- [ ] Rôles vérifiés côté service ; l'identité vient du jeton, jamais du corps de la requête.
- [ ] Accès refusé testé (mauvais rôle, ressource d'un autre utilisateur, jeton expiré).
- [ ] Aucun secret dans le code, la config ou les tests ; secrets lus depuis la configuration prévue.
- [ ] Aucune donnée de santé dans les logs, événements, cache, emails, listes ou messages d'erreur.
- [ ] Entrées validées (Bean Validation alignée sur le schéma) ; pas de concaténation SQL.
- [ ] Mots de passe, codes MFA et jetons : jamais journalisés, comparaisons à temps constant si prévu.

## 6. Tests

- [ ] Les tests vérifient un comportement, pas un détail d'implémentation.
- [ ] Cas d'erreur du catalogue couverts ; tests d'intégration présents en N2 et N3.
- [ ] Pas de `Thread.sleep`, pas de dépendance à l'heure réelle ni à l'ordre d'exécution.
- [ ] Données de test fictives et neutres.

## 7. Front (si concerné)

- [ ] Types issus d'orval, appels via `apiFetch` ; aucun appel `fetch` direct.
- [ ] Jetons gérés uniquement par `AuthProvider` et `tokenStore` ; rien dans `localStorage` hors du prévu.
- [ ] Routes protégées par rôle ; messages d'erreur tirés des codes du contrat.
- [ ] Accessibilité de base : libellés, navigation au clavier, contraste.

## Ce que l'humain vérifie en plus

L'Agent Revue ne voit que le diff. Le relecteur humain vérifie aussi :

- que la fiche demandait bien ce qui a été fait (le bon problème) ;
- que l'Agent Revue n'a rien manqué d'évident (relire au moins les fichiers de production en entier) ;
- en N3, que la branche démarre en local et que le cas nominal fonctionne à la main.
