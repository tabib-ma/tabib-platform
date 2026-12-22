# Rôles et responsabilités

Deux humains, trois rôles d'agent. Chaque responsabilité a **un seul responsable** (R), qui doit
répondre de son résultat.

## Les acteurs

| Acteur | Rôle |
| --- | --- |
| **Oumar** (`@omarbahtoure`) | Responsable technique : modules critiques, contrats, verrous de test, revue finale, intégration, CI, seul à fusionner. |
| **Aubed** (`@Aubed-a11`) | Équipier : modules souples (doctor, notification, front, infra de démo), relecteur des PR d'Oumar. |
| **Agent Tests** | Écrit les tests d'acceptation à partir de la fiche et des contrats. Ne code pas la fonctionnalité. |
| **Agent Dev** | Implémente la fiche jusqu'à ce que les tests verrouillés passent. Ne touche ni aux tests ni aux contrats. |
| **Agent Revue** | Relit la PR avec la grille `revue.md`, dans une session neuve. Ne corrige rien, il signale. |

Un agent n'a **aucun droit** sur GitHub : il ne pousse ni sur `dev` ni sur `main`, ne fusionne pas, ne change
ni les règles ni les secrets. L'humain qui le pilote répond de tout ce qu'il produit.

## Matrice par domaine

R = réalise et répond du résultat · V = valide (relit, peut refuser) · C = consulté · I = informé

| Domaine | Oumar | Aubed | Agents |
| --- | --- | --- | --- |
| **Contrats** (`contracts/`) : ajout, changement | R | V | — (interdit) |
| **ADR** (`docs/adr/`) et document d'architecture | R | C | — |
| **Fiches de tâche** : rédaction | R (ses modules) | R (ses modules) | — |
| **Niveau de rigueur** d'une fiche | R | C | — |
| **Tests N3** : écriture et verrou | R (avec Agent Tests) | I | Agent Tests propose |
| **Tests N2** : écriture et verrou | V (CODEOWNERS sur `src/test`) | R (avec Agent Tests) | Agent Tests propose |
| **Tests N1** | V | R | Agent Dev peut les écrire |
| **Code des modules critiques** (starter, auth, gateway, appointment, assistant) | R | I | Agent Dev exécute |
| **Code des modules souples** (doctor, notification, front, infra de démo) | V | R | Agent Dev exécute |
| **Revue agent** | R (ses PR) | R (ses PR) | Agent Revue exécute |
| **Revue humaine** | R (toutes les PR) | V (les PR d'Oumar, second regard) | — |
| **CI, hooks, règles de branche** (`.github/`, `scripts/`, `lefthook.yml`) | R | I | — (interdit) |
| **Config et secrets** (`config-repo/`, OpenBao, `.env.example`) | R | C | — (interdit) |
| **docker-compose, observabilité, données de démo** (`infrastructure/`) | V | R | Agent Dev exécute |
| **Sécurité** (JWT, MFA, rôles, données de santé) | R | C | — |
| **Intégration** : mise à jour des branches, ordre de fusion | R | C | — |
| **Fusion dans `dev`** | R (seul) | — | — (interdit) |
| **Livraison `dev → main` et tags** | R (seul) | I | — (interdit) |
| **Tests de bout en bout et démo finale** | R | C | Agent Dev exécute |

## Ce que chacun doit garantir

**Oumar garantit** que :
- chaque contrat est cohérent, versionné et vérifié (`npm run contracts`) ;
- chaque fiche N2 ou N3 a ses tests relus et verrouillés **avant** que l'Agent Dev commence ;
- rien n'est fusionné sans CI verte, rapport d'agent complet, revue agent et revue humaine ;
- `dev` redevient verte dans l'heure si elle casse ; `main` est toujours démarrable (`make up`), verte et taguée.

**Aubed garantit** que :
- ses fiches sont complètes avant de lancer un agent (contrats cités, critères d'acceptation, hors périmètre) ;
- l'agent n'a reçu que le pack de contexte prévu, et le brief de `agents.md` ;
- sa PR porte le niveau, le verrou et le rapport de l'agent, et passe `make qa-fast` en local ;
- il signale tout écart de contrat au lieu de le contourner.

**Chaque agent garantit** que :
- il n'a modifié que les fichiers du périmètre de la fiche ;
- les tests verrouillés passent sans avoir été modifiés ;
- son rapport est rempli au format fixé, y compris ce qu'il n'a pas fait.

## Escalade

| Situation | Qui tranche | Comment |
| --- | --- | --- |
| Un contrat semble faux ou incomplet | Oumar | PR `feat(contracts)` séparée, relue par les deux, avant la suite. |
| Un test verrouillé semble faux | Oumar | Nouveau verrou par le responsable du test ; jamais par l'Agent Dev. |
| Une fiche est ambiguë | Le responsable de la fiche | Corriger la fiche, puis relancer l'agent. |
| Désaccord de revue | Oumar | Décision notée dans la PR ; une ADR si elle engage l'architecture. |
| Un agent dépasse son périmètre | Celui qui le pilote | Rejeter ses changements, resserrer le brief, relancer. |
