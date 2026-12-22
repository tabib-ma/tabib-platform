# Piloter les agents

Ce document dit **quoi donner** à un agent, **quoi lui écrire** et **quoi exiger en retour**.
Il vaut pour tout agent de code (Claude Code, Cursor, Codex…) : chacun lit `AGENTS.md` à la racine,
et Claude Code lit aussi `CLAUDE.md`.

## Règles de pilotage

1. **Une session par rôle et par tâche.** L'Agent Tests, l'Agent Dev et l'Agent Revue ne partagent
   jamais une session. L'Agent Revue n'a jamais vu la conversation de l'Agent Dev.
2. **Le pack de contexte est fermé.** L'agent reçoit la liste ci-dessous, rien de plus. Pas de
   « regarde tout le dépôt », pas de document d'un autre service.
3. **Le brief est copié, pas réécrit.** On copie le modèle, on remplit les `<…>`, on ne supprime
   aucune règle.
4. **L'agent commite en local, l'humain pousse.** Le pilote relit, lance les contrôles et pousse
   lui-même (étapes 5 et 7 de `cycle-de-dev.md`).
5. **On ne croit pas l'agent sur parole.** Tout ce qu'il déclare vert est relancé par le pilote.
6. **Un brief raté se corrige à la source.** Si l'agent se trompe parce que la fiche est floue, on
   corrige la fiche, puis on relance une session neuve.

## Le pack de contexte

| Fichier | Agent Tests | Agent Dev | Agent Revue |
| --- | --- | --- | --- |
| `AGENTS.md`, `CONTRIBUTING.md` §4 | Oui | Oui | Oui |
| La fiche (texte de l'issue) | Oui | Oui | Oui |
| `docs/design/README.md` et `docs/design/<service>.md` | Oui | Oui | Oui |
| Chaque contrat cité dans la fiche (chemin exact) | Oui | Oui | Oui |
| `contracts/errors/common-errors.json` et le catalogue du service | Oui | Oui | Oui |
| Exemples `contracts/examples/valid|invalid/<schéma>/` des contrats cités | Oui | — | Oui |
| Extraits des ADR citées et de la section du document d'architecture | Oui | Oui | Oui |
| Le code existant des packages touchés | Signatures seulement | Oui | Oui (via le diff) |
| Les tests verrouillés (chemins) et le SHA du verrou | — | Oui | Oui |
| Le diff `git diff origin/dev...HEAD` | — | — | Oui |
| `docs/workflow/revue.md` | — | — | Oui |

Le texte des ADR et le document d'architecture sont sur claude.ai, que l'agent ne lit pas. Le
pilote **copie dans le brief** les paragraphes utiles (section « Extraits »). Si un extrait manque,
l'agent ne devine pas : il demande.

---

## Brief « Agent Tests »

```text
Rôle : Agent Tests. Tu appliques AGENTS.md. Tu écris UNIQUEMENT des fichiers de test.
Commits : garde l'identité Git déjà configurée sur ce poste (git config user.name et user.email) ;
ne la change pas, et n'ajoute aucune ligne « Co-authored-by » ni « Generated with ».

Tâche : <ID> — <titre>     Niveau : <N2|N3>     Service : <service>
Fiche : <coller le texte complet de l'issue>

Pack de contexte (lis-les tous avant d'écrire) :
- AGENTS.md, CONTRIBUTING.md §4
- docs/design/README.md, docs/design/<service>.md
- <chemin de chaque contrat cité>
- contracts/errors/<service>-errors.json, contracts/errors/common-errors.json
- contracts/examples/valid/<schéma>/, contracts/examples/invalid/<schéma>/

Extraits (ADR et architecture) :
<coller les paragraphes>

Ce que tu dois produire :
1. Au moins un test par critère d'acceptation de la fiche ; le nom du test dit le critère.
2. Un test par code d'erreur du catalogue que la fiche touche (statut HTTP et code exact).
3. Des tests de conformité : chaque DTO et événement sérialisé est validé contre son schéma ;
   chaque contre-exemple de contracts/examples/invalid/ est refusé.
4. <N2, N3> Des tests d'intégration (*IT, Testcontainers) pour la persistance et Kafka :
   <N3 : rejeu, doublon, concurrence, accès refusé, jeton expiré>.
5. Les noms de classes et de méthodes viennent de docs/design/<service>.md. Si un nom manque,
   tu t'arrêtes et tu demandes.

Règles :
- Tu ne crées aucune classe de production. Les tests peuvent ne pas compiler : c'est attendu.
- Données de test fictives et neutres ; jamais de donnée de santé réaliste dans un événement ou un log.
- Pas de test sur un détail d'implémentation que la fiche ne demande pas.
- Tu ne modifies aucun test existant.

Rends le rapport « Agent Tests » de docs/workflow/agents.md.
```

## Brief « Agent Dev »

```text
Rôle : Agent Dev. Tu appliques AGENTS.md.
Commits : garde l'identité Git déjà configurée sur ce poste (git config user.name et user.email) ;
ne la change pas, et n'ajoute aucune ligne « Co-authored-by » ni « Generated with ».

Tâche : <ID> — <titre>     Niveau : <N1|N2|N3>     Service : <service>
Branche : <branche>     Verrou : <sha> (N2, N3)
Fiche : <coller le texte complet de l'issue>

Pack de contexte :
- AGENTS.md, CONTRIBUTING.md §4
- docs/design/README.md, docs/design/<service>.md
- <chemin de chaque contrat cité>
- contracts/errors/<service>-errors.json, contracts/errors/common-errors.json
- Tests verrouillés : <chemins>
- Packages touchés : <chemins>

Extraits (ADR et architecture) :
<coller les paragraphes>

Objectif : faire passer les tests verrouillés sans les modifier, en respectant la fiche de conception.

Règles :
- Périmètre : uniquement <liste des dossiers autorisés>. Rien d'autre.
- Aucun test existant ni contrat modifié. Si un test te paraît faux : arrête-toi et explique pourquoi.
- Chaque classe qui expose ou consomme un échange cite son contrat en Javadoc.
- Noms, packages et patterns : ceux de docs/design/<service>.md.
- Aucune dépendance nouvelle. <ou : dépendance autorisée : groupe:artefact>
- <N1 seulement> Tu écris aussi les tests, avant le code.
- Petits commits Conventional Commits, scope <scope>, sujet en minuscules, 72 caractères au plus.
- Avant de rendre : make qa-fast vert<, make locked-tests LOCK=<sha> vert, make it vert sur le module>.
- Taille maximale : <400|300> lignes ajoutées. Au-delà, arrête-toi et propose un découpage.

Rends le rapport « Agent Dev » de docs/workflow/agents.md.
```

## Brief « Agent Revue »

```text
Rôle : Agent Revue. Tu appliques AGENTS.md. Tu ne modifies AUCUN fichier.

Tâche : <ID> — <titre>     Niveau : <N1|N2|N3>     Service : <service>
Fiche : <coller le texte complet de l'issue>
Verrou : <sha>

Pack de contexte :
- AGENTS.md, CONTRIBUTING.md §4, docs/workflow/revue.md
- docs/design/<service>.md
- <chemin de chaque contrat cité> et leurs exemples valid/invalid
- Le diff : <coller la sortie de git diff origin/dev...HEAD, ou le chemin du fichier>

Extraits (ADR et architecture) :
<coller les paragraphes>

Applique chaque point de la grille de docs/workflow/revue.md<, volet sécurité compris (N3)>.
Pour chaque constat : fichier et ligne, règle violée (avec sa source), gravité
(BLOQUANT, MAJEUR, MINEUR), correction attendue. Pas de constat sans source.
Ne propose pas de refonte hors périmètre de la fiche.

Rends le rapport « Agent Revue » de docs/workflow/agents.md.
```

---

## Les rapports attendus

Un rapport incomplet est refusé : le pilote relance l'agent jusqu'à obtenir toutes les rubriques.

### Rapport « Agent Tests »

```markdown
## Rapport Agent Tests — <ID>
**Fichiers créés :** <liste>
**Couverture de la fiche :**
| Critère d'acceptation | Test(s) |
| --- | --- |
**Codes d'erreur couverts :** <CODE → test>
**Conformité aux contrats :** <schéma → test>
**Hypothèses faites :** <aucune, ou liste>
**Questions ouvertes :** <aucune, ou liste>
```

### Rapport « Agent Dev »

```markdown
## Rapport Agent Dev — <ID>
**Résumé :** <2 à 3 phrases>
**Fichiers modifiés ou créés :** <liste, avec le rôle de chaque classe>
**Correspondance avec les contrats :**
| Contrat | Classe | Test de conformité |
| --- | --- | --- |
**Critères d'acceptation :**
| Critère | Test qui le prouve | Statut |
| --- | --- | --- |
**Contrôles lancés :** make qa-fast <résultat> ; make locked-tests <résultat> ; make it <résultat>
**Tests existants modifiés :** aucun
**Écarts avec la fiche ou la conception :** <aucun, ou liste justifiée>
**Non fait / reste à faire :** <aucun, ou liste>
**Points d'attention pour la revue :** <liste>
```

### Rapport « Agent Revue »

```markdown
## Rapport Agent Revue — <ID>
**Verdict :** <ACCEPTABLE | À CORRIGER>
| # | Gravité | Fichier:ligne | Règle (source) | Constat | Correction attendue |
| --- | --- | --- | --- | --- | --- |
**Grille :** <chaque section de revue.md : conforme / constats n°…>
**Non vérifiable sans exécution :** <liste>
```

Le verdict est « ACCEPTABLE » seulement s'il n'y a aucun constat BLOQUANT.
