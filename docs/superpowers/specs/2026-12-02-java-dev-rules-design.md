# Règles de développement Java : SOLID, architecture, état — conception

Date : 2026-12-02. Branche : `chore/java-dev-rules`, posée sur `feat/network-tester` (pas encore fusionnée dans `main`).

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
- les corrections se font **par-dessus `feat/network-tester`**, sans attendre sa fusion, cycle de `core` compris.

## 2. Règles

Version courte dans `CLAUDE.md` (« Principes de conception »), détail des outils dans `README.md` (« CI : code-quality »).

| Principe | Vérification | Outil |
|---|---|---|
| S : une responsabilité | ≤ 400 lignes par fichier, ≤ 20 classes utilisées | Checkstyle `FileLength`, `ClassFanOutComplexity` |
| S | ≤ 25 méthodes, couplage ≤ 20, pas de `GodClass` (hors classes `*Test`) | PMD |
| D : inversion des dépendances | `world`, `block`, `blockentity`, `item` n'importent pas `network` | ArchUnit |
| Packages | `core` sans Minecraft ni reste du mod, sans cycle ; `src/main` sans client | ArchUnit |
| État global | pas de champ `static` non `final`, pas de collection modifiable dans un champ `static` | règles XPath `StaticNonFinalField` (hors classes `*Test`) et `StaticMutableCollection` |
| Java moderne | `Optional` jamais en champ ni en paramètre de méthode (les constructeurs peuvent en prendre : les codecs Minecraft construisent ainsi records et recettes) | règle XPath `OptionalFieldOrParameter` |
| O, L, I ; cycle de vie ; `record`/`sealed` ; testabilité | relecture | — |

### Où tournent les tests d'architecture

Les tests ArchUnit (`src/test/java/com/ravecraft/mod/architecture/ArchitectureTest.java`, tag `architecture`) sont exclus de `test`. Ils tournent dans la tâche `architectureTest`, qui fait partie de `codeQuality`.

Raison : `build` est le check obligatoire de `main`. Comme deux règles sont rouges sur le code actuel, les mettre dans `build` bloquerait toutes les fusions, y compris celle de `feat/network-tester`.

`code-quality` est un job séparé et non obligatoire. Il reste rouge, et affiche la dette, jusqu'à la fin de la mise en conformité.

Chaque règle a été vérifiée : faussée volontairement, elle détecte bien une violation.

## 3. Violations au 2026-12-02 (base `feat/network-tester` `ef9ef70b`)

236 violations PMD/Checkstyle, 2 règles ArchUnit rouges :

| Règle | Nombre |
|---|---|
| `StaticNonFinalField` | 80 champs |
| `StaticMutableCollection` | 55 champs |
| `OptionalFieldOrParameter` | 24 |
| `CouplingBetweenObjects` | 20 |
| `ClassFanOutComplexity` | 19 classes |
| `FileLength` | 17 fichiers (dont 8 de test) |
| `GodClass` | 14 |
| `TooManyMethods` | 7 |
| ArchUnit `corePackagesHaveNoCycles` | cycles entre `core.acoustics`, `.occlusion`, `.radiation`, `.reverb`, `core.audio.stream`, `core.cable` |
| ArchUnit `gameLogicSendsNoPackets` | 10 classes : `NowPlaying`, `SpeakerCommands`, `SpeakerHandle`, `SpeakerHostNotices`, `SpeakerPlayback`, `SpeakerWatchers`, `StreamOutputNotices`, `StreamSessions` (`world.audio`) ; `NetworkSelections`, `PendingCables` (`world.cable`) |

`MutableStaticState` (PMD) ne voyait que les champs non privés et ne levait rien. La règle `StaticNonFinalField` le remplace et couvre aussi les champs privés. Ces 80 champs sont presque tous dans le client (`ReverbScheduler`, `AcousticRenderer`, `OcclusionScheduler`, `NetworkViewRenderer`, `LocalPlayback`…) ; ils relèvent du chantier 7. Les exceptions sont `AcousticConfig`, `MachineSounds`, `SpeakerBackSlots` et `LocalCableStart`, qui relèvent des chantiers 4 et 5.

## 4. Mise en conformité : chantiers, dans l'ordre

Chaque chantier est un commit (ou une suite de commits) sur `chore/java-dev-rules`, qu'on pourra découper en pull requests successives au moment de pousser. Chacun garde `build` vert, fait disparaître ses violations de `codeQuality` et se relit contre la section 2, y compris les principes vérifiés en relecture. Les changements de structure ont leur propre spec et leur propre plan.

1. **Petites corrections.**
   - `Optional` en champ ou en paramètre (25) : `SpeakerCommands`, `SpeakerQueue`, `MachineRecipe`, `SpeakerBlock`, `SpeakerCommandPayload`, `NetworkFocus`, `CableMesh`, `CableRenderer`, `NetworkViewRenderer`, `SpeakerStates`, `PlayerBand`, `TrackTooltip`, `LibraryIndexStore`, `DecodersTest`, `SocketSpotsTest`.
   - Datagen : `RaveCraftModelProvider` (fan-out), `RaveCraftRecipeProvider` (méthodes).
   - Fichiers de test trop longs : `CableGestureGameTest`, `CableNetworkGameTest`, `CarriedSpeakerGameTest`, `LooseCableGameTest`, `MaterialsGameTest`, `PortableSpeakerGameTest`, `SharedQueueGameTest`, `SpeakerQueueTest` ; fan-out de `CableNetworkGameTest` et `MaterialsGameTest`.
2. **Cycle de `core`**, avec les 4 déplacements :
   - `AcousticSettings` va dans `core.acoustics.settings` ;
   - `Propagation` et `SpeakerAxis` vont dans `core.acoustics.radiation` ;
   - `OutputMatcher.Place` devient `core.cable.SpeakerPlace` ;
   - `StreamFormat` va dans `core.audio`.
   
   `Vec`, `Decibels`, `Bound` et `Shelf` restent dans `core.acoustics`, qui ne dépend alors plus de rien.
3. **`core`, responsabilités** : `OcclusionTracer`, `ContainerTags`, `CableGraph`, `LibraryFolders`, `LibraryIndex`, et le cache statique de `SocketSpots`.
4. **Le jeu ne parle plus au réseau** : une interface d'envoi côté jeu, implémentée par `network`. Les 10 classes ci-dessus passent par elle. Le câblage du cycle de vie quitte `SpeakerNetwork`.
5. **État du serveur** : les collections statiques de `world.audio`, `world.cable`, `world.acoustics` et `network` vont dans un objet créé au démarrage du serveur et jeté à l'arrêt. Les chaînes de `clear()` disparaissent. Classes concernées :
   - `SpeakerHosts`, `SpeakerPlayback`, `SpeakerWatchers`, `StreamSessions`, `PlayerOutputs` ;
   - `CableNetwork`, `CableChanges`, `LocalCableClips`, `NetworkSelections`, `PendingCables` ;
   - `AcousticTags`, `BlockAcoustics` ;
   - `SpeakerNetwork`, `AudioRelay`.
6. **Grosses classes du jeu** :
   - `SpeakerHosts`, `SpeakerPlayback`, `CableNetwork`, `CableGesture`, `CableCodecs`, `LooseCableGesture`, `PendingCables` ;
   - `MachineBlockEntity` ;
   - les blocs `LinkedSpeakerBlock`, `MachineBlock`, `SpeakerBlock`, `TripodBlock` ;
   - `MachineMenu`, `ModBlocks`, `AcousticSettingsJson`.
7. **Client** :
   - l'état statique du client (audio, rendu, écrans) va dans un objet de session, avec `LocalCableClips`, `LocalCableStart`, `SpeakerScreenOpener` et `MachineSounds`, qui sont dans `src/main` mais ne servent qu'au client ;
   - les ordonnanceurs `ReverbScheduler`, `OcclusionScheduler`, `AudioWorker`, `RenderSession` sont découpés, et leurs décisions sortent dans `core`, avec des tests ;
   - `SpeakerScreen`, `RowList`, `FoldersPopup`, `SoundViewRenderer`, `AcousticRenderer`, `NetworkViewRenderer`, `CableRenderer`, `CableMesh`.

## 5. Avancement

| Chantier | État | Ce qui a été fait |
|---|---|---|
| 1 | fait | `Optional` retiré des champs et paramètres ; datagen : `StoneModels` sort de `RaveCraftModelProvider`, les recettes sont réparties entre `KeyedRecipes`, `TableRecipes` et `ProcessingRecipes` (sortie du datagen identique) ; 8 fichiers de test trop longs découpés par thème (les helpers partagés restent dans la classe d'origine, importés en statique) |
| 2 | fait | `AcousticSettings` dans `core.acoustics.settings`, `Propagation` et `SpeakerAxis` dans `core.acoustics.radiation` (avec leurs tests), `OutputMatcher.Place` devenu `core.cable.SpeakerPlace`, `StreamFormat` dans `core.audio` : `corePackagesHaveNoCycles` est vert, `core.acoustics` ne dépend plus d'aucun autre package de `core` |
| 3 | fait | Plus aucune violation dans `core`. `OcclusionTracer` délègue à `DetourPaths`, `Detours` et `Route` ; `ContainerTags` est éclaté en `FlacTags`, `OggTags`, `WavTags` et `BudgetReader` ; l'état de `CableGraph` vit dans `CableStore`, avec des vues `CableSystems`, `CableClips`, `LooseCables` et `DeviceMoves`, `ConnectRules` pour les règles et `SavedCables` pour la relecture ; `SocketSpots` passe d'une `EnumMap` statique à un `switch` exhaustif ; `LibraryFolders` et `LibraryIndex` laissent leur format de fichier à `LibraryFoldersJson` et `LibraryIndexFile` (avec `FolderLists` et `IndexPaths`). Chaque nouvelle classe a son test |
| 4 | fait | `world`, `block`, `blockentity` et `item` n'importent plus `network` : `gameLogicSendsNoPackets` est vert. Les classes de jeu parlent à `AudioNotices` et `CableNotices` (constante `SENT`, lue une fois par le point d'entrée Fabric `ravecraft:notices`), avec des records de `world` (`NowPlayingNotice`, `SpeakerHostNotice`, `StreamOutputsNotice`, `StreamOrder`, `SpeakerState`, `NetworkView`, `PendingStart`) ; `network.NetworkNotices` les traduit en payloads. `Command` et `NewEntry` vivent dans `SpeakerCommands`. Le câblage des événements des enceintes sort de `SpeakerNetwork` vers `world.audio.SpeakerEvents` ; `SpeakerNetwork` ne garde que les récepteurs et leurs quotas. Le chantier 5 remplacera la constante `SENT` par une injection au constructeur |
| 5 | fait | L'état du serveur vit dans le serveur : un mixin sur `MinecraftServer` crée `world.ServerParts` (avec `AudioParts`, `CableParts` et `AcousticConfig`) et `network.PacketLimits` à la fin de son constructeur ; on les lit par `X.of(server)`, via les interfaces `ModServer` et `NetworkServer`. Les classes audio et câbles deviennent des instances, les chaînes de `clear()` disparaissent, les notices passent par le constructeur (la constante `SENT` et le point d'entrée `ravecraft:notices` disparaissent). Les écouteurs de `CableNetwork` et `CableChanges` deviennent les `Event` Fabric `CableSystemChanged` et `CableDevicesTouched`, `SpeakerBackSlots` aussi (chaque finder est abandonné à sa première `LinkageError`). `AcousticTags` ne met plus en cache, `BlockAcoustics.BY_SOUND` est immuable. Spec et plan : `2026-12-02-server-state` |
| 6 | fait | 6a, audio : `SpeakerPlayback` garde la lecture des flux et le cycle de vie, `SpeakerTransport` prend les commandes du lecteur et l'historique, `PlayingSpeakers` ce qui joue (la file vit avec l'enceinte, lue et écrite par `SpeakerHandle.queue()` et `setQueue()`) ; le délai de démarrage d'un flux sort dans `core.queue.StartTimeout` (avec son test). `SpeakerHosts` garde le registre des hôtes et laisse les items au sol à `DroppedSpeakers`, les enceintes portées à `CarriedSpeakers` et les sessions en attente à `ParkedSpeakers`. Spec : `2026-12-02-game-classes-split`, plan `2026-12-02-game-classes-audio` ; 6b, câbles : `CableNetwork` garde le `SavedData` d'un niveau et ses opérations sur le graphe ; la vie des appareils sort dans `CableDevices`, l'index par chunk et ses événements dans `CableChunks`, les clips visés (`at`, `pick`, `unclip`) dans `AimedClips`, la vue d'un appareil dans `CableViews` et le câblage des événements Fabric dans `CableEvents`. La restauration d'une sauvegarde passe dans `CableGraphCodec` (format inchangé). `CableGesture` laisse le clip à `CableClipGesture`, la prise visée à `SocketAim` et les messages de refus à `CableRefusals` ; `LooseCableGesture` laisse les bouts libres à `LooseEnds` ; `PendingCables` laisse le câble porté à `CableStock`. Deux règles passent dans `core.cable` avec leur test : `ConnectResult.refusalKey()` et `LayClips.takeBackRefund`. Plan `2026-12-02-game-classes-cables` ; 6c, blocs, machine, registre, configuration : `MachineBlockEntity` ne garde que `WorldlyContainer` et délègue l'inventaire à `MachineInventory`, la fabrication (process, `ContainerData`, sauvegarde) à `MachineCrafting` et le menu à `MachineMenuProvider` ; `MachineMenu` laisse ses slots et le shift-clic à `MachineSlots`, `isEnergy` passe dans `recipe.MachineEnergy`. Les blocs héritent de classes de base qui gardent le contrat vanilla : `FacingEntityBlock`, `StandingSpeakerBlock` (enceintes), `MachineEntityBlock` (machines), `WaterloggedBlock` (trépied) ; ce qui n'est pas ce contrat sort dans `SpeakerGrille`, `SpeakerPlacement`, `SpeakerSupport`, `TripodParts`, `TripodShapes`, `Waterlogging` et `MachineEffects.showWorking`. `ModBlocks` laisse les propriétés des blocs à `ModBlockProperties` et l'enregistrement à `BlockRegistrar` ; `AcousticSettingsJson` lit la racine et laisse les sections à `ProfilesJson`, `OcclusionJson` et `ReverbJson`, avec `JsonReading` (fichier complet ou non). Sortie du datagen identique. Plan `2026-12-02-game-classes-blocks` |
| 7a | fait | L'état du client vit dans deux objets : `client.ClientParts` pour le jeu (créé par un mixin sur `Minecraft`, avec `Acoustics`, `Library` et `ScreenPreferences`) et `client.SessionParts` pour une connexion (créé par un mixin sur `ClientPacketListener`, jeté avec elle), lus par `X.of(...)`. `ClientEvents` enregistre tous les événements du client (un seul tick). Le code commun atteint le client par `ClientSide.of(level)` (`ClientLevel` l'implémente par mixin, `LocalClientSide` sur la session) : les crochets statiques `LocalCableStart`, `SpeakerScreenOpener` et `MachineSounds` disparaissent, `LocalCableClips` vit avec la connexion. Le moteur audio (`AcousticRenderer`, ses ordonnanceurs, `ListenerState`, `AudioThreadStats`), la bibliothèque et les renderers deviennent des instances ; `ActiveSettings` disparaît. Spec et plan : `2026-12-03-client-state` |
| 7b | fait | Les quatre grosses classes audio se découpent et leurs décisions passent dans `core` avec leurs tests. `RenderSession` numérote ses sorties par `core.audio.stream.OutputRenumbering` et laisse ses groupes reliés à `LinkedGroup`, l'orientation et le volume de l'hôte à `HostPointing`. `AudioWorker` garde le fil, EFX, la pause et le mixage ; les rampes d'occlusion passent dans `OcclusionRamp` et `HeadRamp` (dans `core.acoustics.occlusion`), le gain d'une sortie dans `OutputGain` (dans `core.acoustics.radiation` depuis 7c : dans `occlusion`, il formait un cycle de packages), les sources OpenAL dans `SourcePool`. `OcclusionScheduler` laisse les flux remplacés à `core.acoustics.occlusion.AudibleRoster`, le monde lu (acoustique des blocs, grille, traceur) à `OcclusionWorld` et les traces à `OcclusionTraceOps`. `ReverbScheduler` laisse l'espace d'écoute à `ListenerSpace`, les emplacements S1 et S2 à `SpeakerSpaces`, les échéances à `core.acoustics.reverb.ProbeSchedule`, l'hystérésis à `SpaceMemory` et la publication à `ReverbPublication`. Plan `2026-12-03-audio-classes-split` |
| 7c | fait | Les écrans et le rendu se découpent. Câbles : `core.cable.CableTube` (anneaux et biseaux du tube, avec JOML) et `CablePlug` sortent de `CableMesh` ; `HangingCables` (cache des formes) et `CableVisibility` de `CableRenderer`. Vue du son : `core.acoustics.debug.view.Dashes` et `BlockEntry`, puis `GizmoLines`, `SoundPathGizmos`, `SoundRoomGizmos` et `SoundViewHud`. Vue réseau : `core.cable.NetworkPalette`, puis `NetworkDeviceGizmos`, `NetworkWireGizmos` et `NetworkViewHud`. `RowList` laisse l'appui et le glisser à `core.ui.RowPress`, le défilement à `core.ui.RowScroll` et `ListScrolling`, le dessin à `RowPainter`. `FoldersPopup` laisse les messages à `core.library.FolderOutcome` et la boîte de dialogue système à `FolderDialog`. `SpeakerScreen` laisse le tissu à `SpeakerFabric` et la colonne de la bibliothèque à `LibraryColumn`. Plan `2026-12-06-screens-render-split` |

Restent, après le chantier 6 : 131 violations PMD/Checkstyle (`StaticNonFinalField` 78, `StaticMutableCollection` 28, `CouplingBetweenObjects` 7, `GodClass` 7, `ClassFanOutComplexity` 6, `FileLength` 3, `TooManyMethods` 2), toutes dans le client sauf l'état statique de `LocalCableClips`, `LocalCableStart`, `SpeakerScreenOpener` et `MachineSounds` (dans `src/main` mais au service du client) : c'est le chantier 7. Toutes les règles ArchUnit sont vertes.

Restent, après 7a : 22 violations, toutes de taille (`CouplingBetweenObjects` 7, `ClassFanOutComplexity` 6, `GodClass` 5, `FileLength` 3, `TooManyMethods` 1), dans les classes de 7b (`AudioWorker`, `OcclusionScheduler`, `RenderSession`, `ReverbScheduler`) et de 7c (`SpeakerScreen`, `RowList`, `FoldersPopup`, `SoundViewRenderer`, `NetworkViewRenderer`, `CableRenderer`, `CableMesh`). Plus aucun état statique mutable.

Restent, après 7b : 15 violations, toutes de taille (`GodClass` 5, `ClassFanOutComplexity` 4, `CouplingBetweenObjects` 3, `FileLength` 2, `TooManyMethods` 1), dans les classes de 7c (`SpeakerScreen`, `RowList`, `FoldersPopup`, `SoundViewRenderer`, `NetworkViewRenderer`, `CableRenderer`, `CableMesh`).

Après 7c : 0 violation, `./gradlew codeQuality` est vert (Checkstyle, PMD et ArchUnit). La règle de `CLAUDE.md` est revenue à « `build` et `codeQuality` verts ».
