# Règles de développement Java : SOLID, architecture, état — conception

Date : 2026-12-02. Branche : `chore/java-dev-rules`.

## 1. Objectif

Les règles de code vérifiaient chaque méthode (complexité, imbrication, Javadoc), mais pas la structure des classes et des packages. La revue d'architecture faite avec la carte du code (`tools/codemap`) a pourtant trouvé ses problèmes à ce niveau :

- des classes qui font trop de choses ;
- des cycles entre les packages de `core` ;
- de l'état `static` mutable dans `world.audio` et dans le client ;
- la logique du jeu qui envoie elle-même les paquets réseau.

Cette branche ajoute des règles qui couvrent ces quatre points.

Décisions de l'utilisateur :
- **tout mettre en place**, y compris les règles vérifiées par outil ;
- **ne pas geler les violations actuelles** : aucune liste d'exceptions, le code existant sera corrigé ;
- **les règles d'abord**, puis la mise en conformité partie par partie, en vérifiant chaque partie contre les principes (SOLID notamment) ;
- tests soumis à la taille de fichier et au fan-out, mais pas à `GodClass`, `TooManyMethods` ni `CouplingBetweenObjects` ;
- le cycle de `core` est corrigé **après la fusion de `feat/network-tester`**.

## 2. Règles

Version courte dans `CLAUDE.md` (« Principes de conception »), détail des outils dans `README.md` (« CI : code-quality »).

| Principe | Vérification | Outil |
|---|---|---|
| S : une responsabilité | ≤ 400 lignes par fichier, ≤ 20 classes utilisées | Checkstyle `FileLength`, `ClassFanOutComplexity` |
| S | ≤ 25 méthodes, couplage ≤ 20, pas de `GodClass` (hors classes `*Test`) | PMD |
| D : inversion des dépendances | `world`, `block`, `blockentity`, `item` n'importent pas `network` | ArchUnit |
| Packages | `core` sans Minecraft ni reste du mod, sans cycle ; `src/main` sans client | ArchUnit |
| État global | pas de champ `static` non `final`, pas de collection modifiable dans un champ `static` | PMD `MutableStaticState`, règle XPath `StaticMutableCollection` |
| Java moderne | `Optional` jamais en champ ni en paramètre | règle XPath `OptionalFieldOrParameter` |
| O, L, I ; cycle de vie ; `record`/`sealed` ; testabilité | relecture | — |

### Où tournent les tests d'architecture

Les tests ArchUnit (`src/test/java/com/ravecraft/mod/architecture/ArchitectureTest.java`, tag `architecture`) sont exclus de `test`. Ils tournent dans la tâche `architectureTest`, qui fait partie de `codeQuality`.

Raison : `build` est le check obligatoire de `main`. Comme deux règles sont rouges sur le code actuel, les mettre dans `build` bloquerait toutes les fusions, y compris celle de `feat/network-tester`, dont dépend le cycle de `core`.

`code-quality` est un job séparé et non obligatoire. Il reste rouge, et affiche la dette, jusqu'à la fin de la mise en conformité.

Chaque règle a été vérifiée : faussée volontairement, elle détecte bien une violation.

## 3. Violations au 2026-12-02 (commit de départ `d5a58771`)

131 violations PMD/Checkstyle, 2 règles ArchUnit rouges :

| Règle | Nombre |
|---|---|
| `StaticMutableCollection` | 52 champs |
| `OptionalFieldOrParameter` | 20 |
| `ClassFanOutComplexity` | 16 classes |
| `CouplingBetweenObjects` | 13 |
| `FileLength` | 12 fichiers (dont 6 de test) |
| `GodClass` | 11 |
| `TooManyMethods` | 7 |
| ArchUnit `corePackagesHaveNoCycles` | 1 cycle qui relie 7 packages : `core.acoustics`, `.occlusion`, `.radiation`, `.reverb`, `core.audio.opus`, `core.audio.stream`, `core.cable` |
| ArchUnit `gameLogicSendsNoPackets` | 9 classes de `world` : `NowPlaying`, `PendingCables`, `SpeakerCommands`, `SpeakerHostNotices`, `SpeakerPlayback`, `SpeakerWatchers`, `StreamOutputNotices`, `StreamSessions`, `SpeakerHandle` |

`MutableStaticState` ne lève aucune violation : il n'existe aucun champ `static` non `final`.

## 4. Mise en conformité : chantiers, dans l'ordre

Chaque chantier est une branche et une PR, avec sa propre spec et son propre plan quand il change une structure. Chacun doit laisser `build` vert et faire disparaître ses violations de `codeQuality`. Il se relit contre la section 2, y compris les principes vérifiés seulement en relecture.

1. **Petites corrections** (`refactor/code-rules-quick-wins`) :
   - `Optional` en champ ou en paramètre, 20 cas : `SpeakerCommands`, `SpeakerQueue`, `MachineRecipe`, `SpeakerBlock`, `SpeakerCommandPayload`, `CableMesh`, `SpeakerStates`, `PlayerBand`, `TrackTooltip`, `LibraryIndexStore`, `DecodersTest`, `SocketSpotsTest` ;
   - datagen : `RaveCraftModelProvider` (fan-out), `RaveCraftRecipeProvider` (méthodes) ;
   - les 6 fichiers de test trop longs : `CarriedSpeakerGameTest`, `MaterialsGameTest`, `PortableSpeakerGameTest`, `SharedQueueGameTest`, `SpeakerQueueTest`, et le fan-out de `MaterialsGameTest`.
2. **`core`, hors cycle** (`refactor/core-responsibilities`) :
   - `OcclusionTracer` (taille, couplage, god class) ;
   - `ContainerTags` (taille, god class) ;
   - `LibraryFolders`, `LibraryIndex` (god class) ;
   - `CableGraph` (méthodes) ;
   - `SocketSpots` (cache statique).
3. **Le jeu ne parle plus au réseau** (`refactor/world-network-inversion`) :
   - une interface d'envoi côté jeu, implémentée par `network` ;
   - les 9 classes de `world` ci-dessus passent par elle ;
   - le câblage du cycle de vie quitte `SpeakerNetwork`.
4. **État du serveur** (`refactor/server-state`) :
   - les collections statiques de `world.audio`, `world.cable`, `world.acoustics` et `network` (`SpeakerHosts`, `SpeakerPlayback`, `SpeakerWatchers`, `StreamSessions`, `PlayerOutputs`, `CableNetwork`, `PendingCables`, `AcousticTags`, `BlockAcoustics`, `SpeakerNetwork`, `AudioRelay`) vont dans un objet créé au démarrage du serveur et jeté à l'arrêt ;
   - les chaînes de `clear()` disparaissent.
5. **Grosses classes du jeu** (`refactor/game-responsibilities`) :
   - `SpeakerHosts`, `SpeakerPlayback`, `CableNetwork`, `MachineBlockEntity` ;
   - les blocs `LinkedSpeakerBlock`, `MachineBlock`, `SpeakerBlock`, `TripodBlock` ;
   - `MachineMenu`, `ModBlocks`, `AcousticSettingsJson`.
6. **Client** (`refactor/client-session-state`, peut être découpé en deux) :
   - état statique du client (audio, rendu, écrans) dans un objet de session ;
   - découpe des ordonnanceurs `ReverbScheduler`, `OcclusionScheduler`, `AudioWorker`, `RenderSession`, en sortant leurs décisions dans `core` avec des tests ;
   - `SpeakerScreen`, `RowList`, `FoldersPopup`, `SoundViewRenderer`, `AcousticRenderer`.
7. **Cycle de `core`** (`refactor/core-package-cycles`), après la fusion de `feat/network-tester` : les 4 déplacements déjà conçus (`AcousticSettings` → `core.acoustics.settings` ; `Propagation` et `SpeakerAxis` → `core.acoustics.radiation` ; `OutputMatcher.Place` → `core.cable.SpeakerPlace` ; `StreamFormat` → `core.audio`).

Les chantiers 3 à 6 touchent les mêmes zones que les branches en cours. Avant chacun, vérifier quelles branches sont ouvertes sur ces fichiers.

Une fois le dernier chantier fusionné, `code-quality` redevient vert. La règle de `CLAUDE.md` revient alors à « `build` et `codeQuality` verts ».
