# RaveCraft

Mod Fabric pour **Minecraft 26.3** : du matériel de sonorisation, de DJ et d'éclairage **fonctionnel et réaliste** (enceintes, platines, tables de mixage, projecteurs, consoles lumière…). La progression va de l'enceinte portable au soundsystem de festival.

> 🚧 En développement : la vision est écrite, le premier contenu jouable n'existe pas encore.

| Document | Contenu |
|---|---|
| [docs/SPEC.md](docs/SPEC.md) | Cahier des charges : vision, éléments, progression, idées, sous-projets, avancement |
| [docs/RELEASING.md](docs/RELEASING.md) | Numérotation des versions et procédure de publication |
| [CLAUDE.md](CLAUDE.md) | Environnement de dev, conventions, règles de travail |

---

## Développer

### Prérequis

- **JDK 25** (Temurin). Le `java` du PATH de cette machine est Java 8, donc en ligne de commande :
  ```bash
  export JAVA_HOME="/c/Program Files/Eclipse Adoptium/jdk-25.0.5.8-hotspot"
  ```
- IntelliJ IDEA + plugin *Minecraft Development* (run configs *Minecraft Client*, *Minecraft Server*, *Data Generation*).
- Python 3 + Pillow (textures), Node 24 (MCP blockbench : `npm ci` dans `tools/blockbench-mcp`).

### Versions

| Minecraft | Fabric Loader | Fabric API | Loom | Gradle | Java |
|---|---|---|---|---|---|
| 26.3 | 0.20.1 | 0.166.2+26.3 | 1.19.x | 9.8.2 | 25 |

### Commandes

| Commande | Rôle |
|---|---|
| `./gradlew build` | compile, datagen, tests JUnit, GameTests, jar dans `build/libs/` |
| `./gradlew test` | tests JUnit seuls |
| `./gradlew runGameTest` | GameTests seuls (serveur headless) |
| `./gradlew codeQuality` | règles de code (Checkstyle, PMD, tests d'architecture ArchUnit), hors du build ; rapports dans `build/reports/{checkstyle,pmd}/` et `build/reports/tests/architectureTest/` |
| `./gradlew runDatagen` | régénère blockstates, modèles, loot, tags, recettes (`src/main/generated`, ignoré par git) ; le build le lance si besoin |
| `./gradlew runClient` | lance le jeu |
| `python tools/textures/gen_textures.py` | régénère les textures et les aperçus par famille `art/textures/preview/` |

### Organisation du code

| Dossier | Contenu |
|---|---|
| `src/main/java` | code commun et serveur (`core` = logique pure testable, `registry`, blocs, réseau…) |
| `src/client/java` | rendu, écrans, HUD, datagen |
| `src/test/java` | tests JUnit 5 |
| `src/gametest/java` | GameTests (mod séparé, jamais dans le jar livré) |
| `art/` | sources de travail : modèles Blockbench, brouillons de textures |
| `tools/` | générateur de textures, serveur MCP blockbench |

---

## CI/CD

Trois workflows GitHub Actions, visibles dans l'onglet **Actions** du dépôt.

| Workflow | Déclencheur | Rôle |
|---|---|---|
| **build** (`.github/workflows/build.yml`) | chaque pull request et chaque `push` sur `main` | compiler, tester, produire le jar |
| **code-quality** (`.github/workflows/quality.yml`) | chaque pull request et chaque `push` sur `main` ou `develop` | vérifier les règles de code |
| **release** (`.github/workflows/release.yml`) | push d'un tag `vX.Y.Z` | publier une version sur GitHub |

### CI : `build`

Sur Ubuntu 24.04 avec le JDK 25 Temurin :

1. récupère le code et vérifie que le wrapper Gradle est authentique ;
2. installe Java 25 et met Gradle en cache (les runs suivants sont plus rapides) ;
3. lance `./gradlew build` : compilation, **tests JUnit**, **GameTests**, jar ;
4. publie le check **« Test results »** et un résumé sur la page du run, même si le build échoue ;
5. en cas d'échec, joint le rapport HTML des tests (artefact `test-reports`) ;
6. joint le jar du mod (artefact `Artifacts`).

Les deux familles de tests passent par `check`. Un seul test rouge rend la CI rouge.

| Tests | Où | Rapport XML |
|---|---|---|
| JUnit 5 (logique pure, package `core`) | `src/test/java` | `build/test-results/test/` |
| GameTests (vrai serveur Minecraft headless) | `src/gametest/java` | `build/test-results/gameTest/` |

Les résultats se lisent sur la page du run (**Summary**), dans le check « Test results » d'un commit ou d'une pull request, ou en ligne de commande :

```bash
gh run list --limit 5
```

```bash
gh run view --log-failed
```

### CI : `code-quality`

Un job séparé du build, qui lance `./gradlew codeQuality` : **Checkstyle** (`config/checkstyle/`) et **PMD** (`config/pmd/ruleset.xml`) sur tous les source sets, puis les tests d'architecture **ArchUnit** (`architectureTest`) sur les classes compilées de `src/main` et de `src/client`. Une seule violation le rend rouge. Le résumé du run (**Summary**) donne, comme pour les tests, le total par source set, le nombre par règle et le détail de chaque violation par fichier (ligne, règle, message). Les 10 premières apparaissent aussi en annotations sur le diff de la pull request. Les rapports HTML sont joints en cas d'échec (artefact `code-quality-reports`). En local, `python tools/ci/quality_summary.py` affiche le même résumé après `./gradlew codeQuality`.

| Famille | Règles |
|---|---|
| Complexité (PMD) | complexité cognitive ≤ 15, cyclomatique ≤ 10, ≤ 60 instructions par méthode |
| Imbrication (Checkstyle) | 2 niveaux de `if` et de boucles, pas de `try` dans un `try`, ≤ 3 `&&`/`\|\|` par condition, ≤ 6 paramètres, ≤ 4 `return` |
| Responsabilité unique (SOLID S) | ≤ 400 lignes par fichier et ≤ 20 classes utilisées (Checkstyle `FileLength`, `ClassFanOutComplexity`) ; ≤ 25 méthodes, couplage ≤ 20, pas de `GodClass` (PMD, classes de test dispensées) |
| Architecture (ArchUnit, tâche `architectureTest`) | `core` n'importe ni Minecraft, ni Fabric, ni le reste du mod ; aucun cycle entre les packages de `core`, ni entre ses familles (`audio`, `mixer`…) ; `config` n'importe ni `world` ni `network` ; `world` n'importe ni `block`, ni `blockentity`, ni `item`, ni `menu` ; chaque package de `src/main` n'utilise que ceux permis par le tableau `LAYERS` du test ; aucun cycle entre les familles de `world` (`cable`, `audio`, `acoustics`…) ni entre celles de `client` ; aucune nouvelle paire de packages qui s'importent l'un l'autre (celles d'aujourd'hui sont listées dans le test, à réduire) ; côté client, le son, la bibliothèque et le rendu n'importent aucun écran ; `src/main` n'importe jamais le client ; `world`, `block`, `blockentity` et `item` n'importent pas `network` (inversion des dépendances) |
| État global (PMD) | pas de champ `static` non `final`, même privé (`StaticNonFinalField`, classes de test dispensées), pas de collection ou de map modifiable dans un champ `static` (`StaticMutableCollection`) |
| Java moderne (PMD) | `Optional` jamais en champ ni en paramètre (`OptionalFieldOrParameter`) |
| Appels interdits | `System.out`/`err`, `printStackTrace()`, `Thread.sleep` (sauf `StreamPacing`), `fromNamespaceAndPath(MOD_ID, …)` au lieu de `RaveCraft.id` |
| Javadoc (Checkstyle) | chaque classe ; chaque méthode publique ou protégée ; les autres méthodes au-delà de 10 lignes. Première phrase terminée par un point. Sur une méthode publique, `@param` pour chaque paramètre (types `<T>` compris) et `@return` si elle renvoie quelque chose ; ailleurs, facultatifs mais cohérents et non vides. Tests et mixins dispensés |
| Lisibilité | accolades obligatoires, pas de `catch` vide, pas de code inutilisé, pas de nombre magique dans `core`, nommage standard |

Les exceptions de portée sont dans `config/checkstyle/suppressions.xml`. Aucune exception fichier par fichier : on corrige le code. Les principes de conception qui ne se vérifient qu'en relecture (SOLID O, L, I ; cycle de vie ; Java moderne ; testabilité) sont dans [CLAUDE.md](CLAUDE.md).

Les règles SOLID, d'architecture et d'état global sont plus récentes que le code : `code-quality` reste rouge tant que les violations existantes ne sont pas corrigées. Elles ne sont pas gelées dans une liste d'exceptions. La liste et l'ordre de mise en conformité sont dans [la spec des règles](docs/superpowers/specs/2026-12-02-java-dev-rules-design.md).

### CD : `release`

Pousser un tag `v` + `mod_version` (par exemple `v0.2.0`) :

1. le workflow refuse le tag s'il ne correspond pas à `mod_version` dans `gradle.properties` ;
2. il relance le build complet. Si un test échoue, aucune release n'est créée ;
3. il crée la **release GitHub** `RaveCraft X.Y.Z (Minecraft 26.3)` avec le jar et des notes générées à partir des commits. Les versions `0.x` et celles à suffixe (`-beta.1`) sont publiées en pré-release.

Procédure complète : [docs/RELEASING.md](docs/RELEASING.md).

### Pas encore en place

- publication sur Modrinth et CurseForge (il faudra un jeton API dans les secrets du dépôt) ;
- GameTests côté client (désactivés).

### Protection de `main`

CI `build` verte obligatoire, pull request requise, force-push et suppression interdits, squash merge uniquement, branches supprimées après fusion.

---

## Contribuer

- Toute fonctionnalité passe par une branche `<type>/<sujet>` (`feat/`, `fix/`, `docs/`, `ci/`, `refactor/`, `chore/`) et une pull request.
- Les PR suivent le modèle [.github/pull_request_template.md](.github/pull_request_template.md) et sont fusionnées en **squash merge** une fois la CI verte.
- Règles complètes : section Git de [CLAUDE.md](CLAUDE.md).

---

## Licence

| Partie | Licence | Fichier |
|---|---|---|
| Code (Java, build, outils, données générées) | **LGPL-3.0-only** | [LICENSE](LICENSE), avec le texte de la GPL-3.0 dans [COPYING](COPYING) |
| Assets (textures, icône, sons, modèles faits main, `art/`) | **CC BY-NC-SA 4.0** | [LICENSE-ASSETS.md](LICENSE-ASSETS.md) |
| Bibliothèques embarquées (décodeurs MP3 et FLAC) | **LGPL** (leurs propres licences) | [LICENSE-THIRD-PARTY.md](LICENSE-THIRD-PARTY.md) |

En bref : on peut utiliser le code et faire des addons, mais une version modifiée de RaveCraft doit rester open source sous la même licence. Les assets peuvent être réutilisés en citant RaveCraft, sans usage commercial et sous la même licence.
