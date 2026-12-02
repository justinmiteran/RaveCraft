# Chantier 6 : découper les grosses classes du jeu

Sixième chantier de la mise en conformité ([2026-12-02-java-dev-rules-design.md](2026-12-02-java-dev-rules-design.md), section 4). Le chantier 5 a mis l'état du serveur dans des instances (`ServerParts`) ; ce chantier découpe les classes de `src/main` (hors client) que l'outil juge trop grosses ou trop couplées.

## But

`codeQuality` ne lève plus `GodClass`, `TooManyMethods`, `CouplingBetweenObjects`, `ClassFanOutComplexity` ni `FileLength` sur les 15 classes ci-dessous. Le comportement du mod ne change pas.

## Violations de départ (après le chantier 5)

| Classe | Lignes | Violations |
|---|---|---|
| `world.audio.SpeakerPlayback` | 486 | GodClass, TooManyMethods, FileLength |
| `world.cable.CableNetwork` | 486 | Coupling 37, FanOut, TooManyMethods, FileLength |
| `world.audio.SpeakerHosts` | 426 | Coupling 32, FanOut, FileLength |
| `world.cable.PendingCables` | 393 | GodClass, Coupling 22 |
| `blockentity.MachineBlockEntity` | 380 | GodClass, Coupling 22, FanOut, TooManyMethods |
| `world.cable.CableGesture` | 312 | GodClass, Coupling 22 |
| `menu.MachineMenu` | 326 | FanOut |
| `config.AcousticSettingsJson` | 277 | Coupling 27, FanOut |
| `registry.ModBlocks` | 267 | FanOut |
| `block.LinkedSpeakerBlock` | 222 | Coupling 27, FanOut |
| `world.cable.LooseCableGesture` | 192 | Coupling 21 |
| `block.SpeakerBlock` | 168 | Coupling 27, FanOut |
| `block.TripodBlock` | 158 | FanOut |
| `block.MachineBlock` | 151 | Coupling 22, FanOut |
| `world.cable.CableCodecs` | 127 | Coupling 24 |

Seuils : 20 classes (couplage PMD et fan-out Checkstyle), 400 lignes, 25 méthodes.

## Règles communes

- **Découper par responsabilité**, pas par taille : chaque nouvelle classe a un rôle qu'on dit en une phrase (sa Javadoc). Pas de classe « Utils » ni de découpage arbitraire pour passer sous un seuil.
- **Comportement constant** : les GameTests et les tests JUnit restent verts sans changer ce qu'ils vérifient. Seuls leurs appels changent quand une méthode change de classe.
- **Points d'entrée stables** quand c'est possible : `X.of(server)` reste l'accès ; une classe découpée peut garder une façade mince qui délègue, si cela évite de réécrire des dizaines d'appelants et si la façade elle-même passe sous les seuils.
- **Décisions testables vers `core`** : une règle pure qui apparaît en découpant (paiement d'un câble, clé du message de refus, empilement…) sort dans `core` avec son test JUnit.
- **Instances, pas de statique modifiable** : les nouvelles parties d'état sont des champs d'`AudioParts` ou de `CableParts`, créées au constructeur (chantier 5).
- **Contrat vanilla** (principe L) : les blocs, block entities et menus gardent leurs surcharges et leurs appels à `super` ; seuls leurs détails sortent.

## 6a : audio (`world.audio`)

### `SpeakerPlayback` → trois classes

| Classe | Rôle | Méthodes |
|---|---|---|
| `SpeakerPlayback` (reste) | La lecture des flux : début, fin, résultat, chunks, `tick`, connexion et déconnexion d'un joueur, pauses et reprises liées au cycle de vie d'une enceinte | `onStreamStarted`, `onStreamClose`, `onStreamResult`, `onChunk`, `tick`, `onJoin`, `onDisconnect`, `pauseAt`, `pauseRemoved`, `stopAt`, `resume`, `pauseAll`, `isPlaying`, `start` |
| `SpeakerTransport` (nouveau) | Les commandes du lecteur sur une enceinte | `play`, `clear`, `pause`, `stop`, `advance`, `previous`, `removeEntry`, `dropUnreadable` |
| `LiveQueues` (nouveau) | La file vivante de chaque enceinte et son historique : ce qui est stocké, ce qui joue, ce qui doit être sauvegardé | `liveQueue` (×2), `detach`, `queueOf`, `update`, `markDirty`, `historyOf` |

Les trois sont des champs d'`AudioParts`. `SpeakerCommands` appelle `SpeakerTransport` au lieu de `SpeakerPlayback`.

### `SpeakerHosts` → deux classes

| Classe | Rôle | Méthodes |
|---|---|---|
| `SpeakerHosts` (reste) | Où se trouve chaque enceinte et le suivi de ses hôtes (bloc posé, joueur, objet au sol), l'arrivée sur un nouvel hôte | `handle`, `placed`, `removed`, `destroyed`, `stored`, `isTracked`, `arrived`, `forgetId`, `blockHost`, `tick` |
| `CarriedSpeakers` (nouveau) | Les enceintes portées ou lâchées : objets au sol, pertes, mise en attente des sessions et reprise | `carried`, `dropped`, `placeDropped`, `droppedRemoved`, `disconnected`, `retryDrops`, `settle`, `settleDrop`, `park`, `reportUnticked`, `parkedQueue`, l'enum `DropLoss` |

`SpeakerHosts.tick` appelle `CarriedSpeakers` pour les expirations.

## 6b : câbles (`world.cable`)

### `CableNetwork` → quatre classes

| Classe | Rôle |
|---|---|
| `CableNetwork` (reste) | Le réseau d'un niveau : ses opérations sur le graphe (`connect`, `leave`, `resume`, `pick`, `join`, `clipAt`, `unplug`, `unclip`), `get(level)`, `graph()`, `flush` |
| `CableDevices` (nouveau) | La vie des appareils : `blockChanged`, `removed`, `canMove`, `move`, `powered`, `clipLost` |
| `CableChunks` (nouveau) | L'index des appareils par chunk : `chunkLoaded`, `chunkUnloaded`, `devicesIn`, `loadedSpeakers` |
| `CableViews` (nouveau) | Ce que voit un joueur : `views`, `view` (×2), `spot` |

`CableNetwork` tient les trois autres, qui partagent son graphe et son `CableChanges`. Les appelants extérieurs passent par `CableNetwork.get(level).devices()`, `.chunks()`, `.views()`.

### `PendingCables` → deux classes

| Classe | Rôle |
|---|---|
| `PendingCables` (reste) | Les débuts de câble en cours, par joueur : `start`, `startFrom`, `addClip`, `prune`, `takeBack`, `pause`, `cancel`, `laid`, `tick`, `held`, les notices |
| `CableStock` (nouveau, statique sans état) | Le câble que le joueur porte : `take`, `refund`, `holds`, et `reaches`, `gone`, `last` |

La règle de remboursement (combien de câble rendre pour combien de clips retirés) va dans `core.cable` si elle n'y est pas déjà, avec son test.

### `CableGesture` → trois classes

| Classe | Rôle |
|---|---|
| `CableGesture` (reste) | L'aiguillage d'un clic avec un câble en main : `use`, `click`, `leftToOffHand`, `unplugs`, `unplug`, `letGo`, `give`, `keepHeld` |
| `CableRefusals` (nouveau) | Le message montré au joueur quand une connexion est refusée : `refuse` (×2). La table `ConnectResult` → clé de traduction (`key`) va dans `core.cable` avec son test |
| `SocketAim` (nouveau) | La prise visée sur un appareil : `device`, `aimed`, `free`, `stillFree`, `taken`, `holds` |

### `LooseCableGesture` et `CableCodecs`

- `LooseCableGesture` (couplage 21) : la recherche du bout libre visé (`looseEndNear`, `isEnd`, `colorOf`) rejoint `SocketAim` ou une petite classe `LooseEnds`.
- `CableCodecs` (couplage 24) : les codecs des valeurs de `core.cable` (`Clip`, `Segment`, `LooseCable`, `SocketRef`…) restent ; la restauration d'un graphe (`Placed`, `placed`, `restore`, `warnIfUnreadable`) sort dans `CableGraphCodec`.

## 6c : blocs, machine, registre, configuration

### `MachineBlockEntity` → trois classes

| Classe | Rôle |
|---|---|
| `MachineBlockEntity` (reste) | Le contrat vanilla : `serverTick`, sauvegarde, menu, `ContainerData`, accesseurs (`kind`, `progress`, `total`, `energy`) |
| `MachineInventory` (nouveau) | Les emplacements : l'interface `WorldlyContainer` (`getItem`, `setItem`, `removeItem`, `canPlaceItem`, `getSlotsForFace`…), `fitsInput` |
| `MachineCrafting` (nouveau) | Une fabrication : `findRecipe`, `resultId`, `outputFits`, `refuel`, `isEnergy`, `craft`, `input` |

La block entity délègue à ses deux parties ; `WorldlyContainer` reste implémenté par la block entity (les hoppers le demandent), ses méthodes deviennent des délégations d'une ligne.

### Les blocs

Le couplage des blocs vient surtout des types vanilla qu'une surcharge impose. On sort ce qui n'est pas le contrat :

- `LinkedSpeakerBlock` : les gestes de la grille (ôter, remettre) vont dans `SpeakerGrille` ; le débranchement passe déjà par `CableGesture`.
- `SpeakerBlock` : le placement (`setPlacedBy`, lien avec `SpeakerHosts`) et le clic sans objet vont dans `SpeakerPlacement`.
- `LinkedSpeakerBlock`, `SpeakerBlock` : la survie et l'empilement (`canSurvive`, `support`, `isPlate`) passent par `core.speaker.StackRules`, déjà existant, et une aide commune `SpeakerSupport`.
- `TripodBlock` : la casse des parties (`playerWillDestroy`, `isPart`) va dans `TripodParts`.
- `MachineBlock` : l'animation (`animateTick`, particules et sons) va dans `MachineEffects`.

### `MachineMenu`

Le transfert rapide (`quickMoveStack`, `moveFrom`, `moveIntoMachine`, `mergeIntoInputs`) sort dans `MachineSlots`, avec la classe interne `MachineSlot`. Le menu garde le contrat vanilla et ses accesseurs.

### `ModBlocks`

Un registre par famille, chacun avec son `init()` appelé par `ModBlocks.init()` :
- `ModSpeakerBlocks` : enceintes, enceintes liées, sources, tripode ;
- `ModMachineBlocks` : machines ;
- `ModStoneBlocks` : schiste, minerais, blocs de stockage, truss.

Les listes publiques (`speakers()`, `machines()`, `ores()`…) suivent leur famille. `ModBlocks` garde `register` et les propriétés communes. Les constantes de bloc changent de classe : les appelants (datagen, tests, onglets créatifs) sont réécrits.

### `AcousticSettingsJson`

Un lecteur par section, chacun dans `config.json` : `OcclusionJson` (occlusion, milieux, matériaux), `ReverbJson` (réverbération, écho, fluides), `ProfilesJson` (profils d'appareils, dimensions). `AcousticSettingsJson` garde `read`, `write`, `Result` et `Reading`, et assemble.

## Hors périmètre

- Le client (chantier 7) et les quatre classes de `src/main` au service du client (`LocalCableClips`, `LocalCableStart`, `SpeakerScreenOpener`, `MachineSounds`).
- Toute nouvelle fonctionnalité ou tout changement de format de sauvegarde : les codecs écrivent et relisent exactement les mêmes données.

## Ordre et livraison

Trois plans, exécutés l'un après l'autre sur `chore/java-dev-rules` :
1. `2026-12-02-game-classes-audio.md` (6a) ;
2. `2026-12-02-game-classes-cables.md` (6b) ;
3. `2026-12-02-game-classes-blocks.md` (6c).

Chaque plan finit par `build` vert, ses violations disparues de `codeQuality` et une ligne au tableau « Avancement » de la spec des règles.

## Tests

- Les 369 GameTests et les tests JUnit restent verts ; leurs assertions ne changent pas.
- Chaque règle sortie dans `core` a son test JUnit, écrit avant (rouge, puis vert).
- La sauvegarde des câbles est relue à l'identique : les GameTests de `CableCodecs` existants le couvrent ; si aucun ne relit un graphe sauvegardé avant le découpage, on en ajoute un d'abord.

## Décisions

- **Façades minces plutôt que réécriture des appelants** quand une classe a beaucoup d'appelants (`CableNetwork`, `SpeakerPlayback`) : coût si c'est faux, une indirection de plus à retirer plus tard.
- **`MachineBlockEntity` garde `WorldlyContainer`** au lieu de l'exposer par une autre classe : les hoppers et les comparateurs le cherchent sur la block entity.
- **Les noms ci-dessus sont des cibles** : un plan peut en changer un s'il découvre en lisant le code qu'une méthode appartient à un autre rôle ; il le note comme ruling.
- **6a, `LiveQueues` devient `PlayingSpeakers`** (ruling) : la file stockée vit déjà avec l'enceinte ; `SpeakerHandle` gagne `queue()` et `setQueue()`, et `PlayingSpeakers` ne garde que ce qui joue (session, entrée, horloge). L'historique va dans `SpeakerTransport`. Coût si c'est faux : un déplacement de méthodes entre deux classes du même package.
- **6a, `SpeakerHosts` en quatre classes au lieu de deux** (ruling) : avec le seul `CarriedSpeakers` de la spec, `SpeakerHosts` restait au-dessus de 20 en couplage. Les items au sol vont dans `DroppedSpeakers`, les enceintes portées dans `CarriedSpeakers`, les sessions en attente de leur id dans `ParkedSpeakers`. Coût si c'est faux : trois petites classes à refusionner.
- **6a, le délai de démarrage d'un flux sort dans `core.queue.StartTimeout`** : règle pure trouvée en découpant, testée en JUnit.
- **6b, `CableNetwork` en six classes au lieu de quatre** (ruling) : après `CableDevices`, `CableChunks` et `CableViews`, le couplage restait à 25. Le câblage des événements Fabric sort dans `CableEvents` (un seul point d'enregistrement par sous-système), et `clipAt`, `pick` et `unclip` dans `AimedClips` (`network.aimedClips().at(...)`). Coût si c'est faux : deux petites classes à refusionner.
- **6b, `chunkLoaded` et `chunkUnloaded` vont dans `CableChunks`**, comme le veut la spec, et non dans `CableNetwork` comme le proposait le plan : `CableChunks` tient le réseau et y lit `changes()`, `isDirty()` et `level()`.
- **6b, `CableViews.at(graph, pos)` sans façade** : ses deux appelants (`CableDevice`) passent par `CableViews.at(CableNetwork.get(level).graph(), pos)` ; une façade aurait gardé `CableView` dans le couplage de `CableNetwork`.
- **6b, `CableGraphCodec` est public** : un GameTest d'un autre package relit une sauvegarde par `GRAPH`.
- **6b, les bouts libres vont dans `LooseEnds`** plutôt que dans `SocketAim` : ce sont des clips de câbles libres, pas des prises.
- **6b, `keepHeld` va dans `CableClipGesture`** (plan) plutôt que de rester dans `CableGesture` (spec) : il ne sert qu'aux clips d'une pose.
- **6b, la règle de remboursement est `LayClips.takeBackRefund`** : `refund` ne fait que rendre des objets ; le calcul (un objet par clip payé repris, jamais le morceau possédé) était dans `PendingCables.takeBack`. `CableReach` n'a pas été nécessaire.
- **6c, `isEnergy` passe dans `recipe.MachineEnergy`** : c'est une règle sur les recettes d'énergie, partagée par la block entity et le menu.
- **6c, `MachineCrafting` tient le process, le `ContainerData` et leur sauvegarde** (ruling) : la spec ne nommait que le calcul ; les clés `energy`, `energy_capacity`, `progress` et `recipe` vont avec l'état qu'elles décrivent. `MachineMenuProvider` sort en record, et `MachineEntityBlock` surcharge `getMenuProvider`. Coût si c'est faux : un déplacement entre deux classes du même package.
- **6c, les tâches 1 et 2 partagent un commit, et `MachineSlots` ajoute aussi les slots** : `MachineMenu` et `MachineBlockEntity` changeaient ensemble (la block entity n'est plus le `MenuProvider`).
- **6c, des classes de base plutôt que des helpers** (ruling) : Checkstyle compte aussi les helpers du même package dans le fan-out ; sortir du code vers un helper ne baisse le compte que s'il emporte plusieurs types. `FacingEntityBlock`, `StandingSpeakerBlock`, `MachineEntityBlock` et `WaterloggedBlock` gardent le contrat vanilla (appels à `super`) ; `ContainerBlocks` a été retiré. Coût si c'est faux : une profondeur d'héritage de plus.
- **6c, `showWorking` va dans `MachineEffects`**, qui existait déjà pour les effets de la machine.
- **6c, `SpeakerSupport.at` est public** : `LinkedSpeakerItem` (package `item`) y lit le support sous l'enceinte qu'il pose.
- **6c, `TripodShapes` et `Waterlogging` en plus de la spec** : les formes du trépied et l'eau restaient au-dessus des seuils dans `TripodBlock`.
- **6c, les enceintes restent sans `rotate` ni `mirror`** : elles n'en avaient pas, le comportement ne change pas.
- **6c, `ModBlocks` en trois classes** (ruling) : avec `ModBlockProperties` seul, le fan-out restait à 26 ; l'enregistrement (`register`, `registerSimple`, `stairs`) sort dans `BlockRegistrar`. Coût si c'est faux : une petite classe à refusionner.
- **6c, `AcousticSettingsJson` gagne `JsonReading`** : le suivi « fichier complet » (`Reading`) et les helpers `named`, `asObject` et `addMissing` sont partagés par les trois lecteurs de section. Un test de filet (`malformedEntriesTakeTheirDefaults`) fixe le comportement des entrées mal formées avant le découpage.
