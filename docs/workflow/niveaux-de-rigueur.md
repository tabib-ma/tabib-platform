# Niveaux de rigueur

Chaque fiche porte un niveau, fixé par Oumar. Le niveau décide **qui écrit les tests, quand
ils sont figés, et combien de contrôles** la PR subit. Dans le doute, on prend le niveau au-dessus.

## Comment choisir

| Question | Si oui |
| --- | --- |
| Touche à l'authentification, aux jetons, aux rôles, aux clés, au MFA ou aux secrets ? | N3 |
| Peut créer une incohérence de données (double réservation, événement perdu ou dupliqué) ? | N3 |
| Peut exposer une donnée de santé, ou décider d'une urgence ? | N3 |
| Produit ou consomme un événement Kafka, ou une API dont un autre service dépend ? | N2 au moins |
| Contient une règle métier (calcul de créneaux, transitions, validation) ? | N2 au moins |
| Écran, CRUD simple, gabarit, configuration de démo, documentation ? | N1 |

## Ce que chaque niveau exige

| Exigence | N1 — simple | N2 — standard | N3 — critique |
| --- | --- | --- | --- |
| Fiche complète (`fiche-tache.md`) | Oui | Oui | Oui, relue par Oumar avant tout |
| Qui écrit les tests | Agent Dev, avec le code | Agent Tests, **avant** le code | Agent Tests, **avant** le code, puis Oumar les reprend |
| Relecture des tests avant le code | Non | Oui, par le pilote | Oui, ligne à ligne, par Oumar |
| Verrou (`Verrou : <sha>` dans la PR) | Facultatif | **Obligatoire** (vérifié par la CI) | **Obligatoire** (vérifié par la CI) |
| Tests de conformité aux contrats | Si un contrat est touché | Oui, pour chaque DTO et événement | Oui, plus les contre-exemples de `contracts/examples/invalid/` |
| Tests d'intégration (Testcontainers) | Non | Oui pour la persistance et Kafka | Oui, y compris les cas d'échec (rejeu, doublon, concurrence) |
| Cas d'erreur couverts | Principaux | Tous les codes du catalogue touchés | Tous, plus sécurité (accès refusé, jeton expiré, rôle faux) |
| Taille de la PR | < 400 lignes | < 400 lignes | < 300 lignes |
| Revue par l'Agent Revue | Facultative | Obligatoire | Obligatoire, avec le volet sécurité de `revue.md` |
| Revue humaine | Diff et capture d'écran | Diff complet | Diff complet + exécution locale par Oumar |
| Nouvelle dépendance Maven ou npm | Accord d'Oumar | Accord d'Oumar | Accord d'Oumar et justification dans la PR |
| Qui fusionne | Oumar | Oumar | Oumar, jamais le jour même de l'ouverture sans relecture complète |

## Les contrôles automatiques, tous niveaux

Ils s'appliquent à chaque PR, quel que soit le niveau (voir `CONTRIBUTING.md` §5) :
contrats, nom de branche, commits, titre, taille, secrets, formatage, nommage, tests unitaires,
ArchUnit, tests d'intégration, couverture JaCoCo ≥ 80 % sur domaine et application, Trivy, Semgrep.

La CI lit deux lignes de la description de la PR :

```
Niveau : N2
Verrou : 3f2a9c1
```

- `Niveau` absent : avertissement.
- `Niveau : N2` ou `N3` sans `Verrou` : la PR est refusée.
- `Verrou` présent : la CI exécute `scripts/check-locked-tests.sh` et refuse la PR si un test
  existant ou un fichier de `contracts/` a changé après ce commit.

La CI lit la description au moment du push. Si vous la corrigez après coup, fermez puis rouvrez
la PR pour relancer les contrôles.

## Le niveau des modules

Le niveau est fixé par fiche dans [backlog.md](backlog.md). En résumé :

| Module | Niveau dominant |
| --- | --- |
| platform-starter, auth-service, api-gateway | N3 |
| appointment-service | N3 (lectures et statistiques : N2) |
| assistant-service | N3 pour l'urgence, N2 pour le reste |
| doctor-service | N2 (publication des horaires, ADR-28 : N3 ; spécialités : N1) |
| notification-service | N2 |
| frontend | N1 (socle, jetons et garde de rôles : N2) |
| infrastructure, démo, documentation | N1 (secrets et config-repo : N3) |
