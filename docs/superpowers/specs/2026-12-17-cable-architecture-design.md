# Architecture de `core.cable` : un seul trajet du signal, six packages

Date : 2026-12-17. Branches : `refactor/signal-path`, puis `refactor/cable-packages`, au-dessus de `feat/digital-scenes` (PR 53).

## Problème

`core.cable` contient 63 classes à plat. Elles mêlent le graphe des câbles, les clips, le trajet du signal, la forme dessinée des câbles et le testeur réseau. L'analyse des dépendances montre trois défauts de structure. Le reste est sain et demande seulement du rangement.

1. **Deux parcours du signal.** `SignalFlow` trouve quelles enceintes jouent, `MixPaths` par quelles tables passe le son. Chacun décide de son côté ce que fait un signal qui entre dans un ampli, une table ou une enceinte.
2. **Type d'appareil testé à la main.** Une dizaine de classes testent `isPlayer()`, `isAmplifier()`, `isMixer()` ou `instanceof`. Dans les deux parcours et dans `SocketSpots`, ce qui n'est pas reconnu suit le cas de l'enceinte. Un nouvel appareil compilerait donc sans être traité.
3. **Cycle entre le graphe et le signal.** `CableSystems` appelle `SignalFlow` et `MixPaths`, qui lisent `CableStore`, l'intérieur du graphe. C'est le seul cycle qui empêche le découpage.

## Deux bugs corrigés avant le refactor

Corrigés le 2026-12-17 dans `feat/mixer-settings` (PR 45), puis reportés jusqu'à la PR 53. Les deux parcours se contredisaient dans deux cas, vérifiés sur le code de la PR 53 avec des graphes d'essai :

| Cas | `SignalFlow` | `MixPaths` |
|---|---|---|
| La sortie d'un ampli branchée sur une entrée de table | Le signal s'arrête à la table | Le signal traverse la table |
| Cinq tables ou plus en série | L'enceinte joue | Aucun chemin trouvé (`MAX_HOPS` = 4) |

Conséquences, lues dans le code et non vérifiées en jeu :

- **Premier cas :** si l'enceinte reçoit aussi un signal correct par la même table, le signal amplifié s'y ajoute.
- **Second cas :** sans chemin, l'enceinte est rendue comme si elle était branchée directement sur le lecteur. Les réglages de toutes les tables sont ignorés.

Ces bugs changent ce que l'on entend, donc ils ne se corrigent pas dans un refactor. `MixPaths` est né dans la PR 45 (`feat/mixer-settings`) : la correction va là, avec ses tests, puis remonte la pile. Elle passe **avant** ce refactor.

- **Premier cas :** `MixPaths` retient que le signal sort d'un ampli, et s'arrête à l'entrée d'une table ou d'un autre ampli, comme `SignalFlow`.
- **Second cas :** l'enceinte est muette, et le testeur réseau dit pourquoi. C'est une nouvelle valeur de `Mute` (`TOO_MANY_TABLES`), avec ses traductions. `SignalFlow` demande à `MixPaths` quelles enceintes ont un chemin, seulement quand un signal a traversé plus de `MAX_HOPS` tables : un chemin plus court peut encore atteindre l'enceinte.

## Décisions

### Étape 1 : `refactor/signal-path`

1. **Une seule classe décide du passage dans un appareil.** `SignalPassage.of(graph, entrée, puissance)` dit ce que devient un signal qui entre par une prise. `puissance` est vrai quand il sort d'un ampli. La réponse est une `sealed interface` :

   | Réponse | Sens | Contenu |
   |---|---|---|
   | `Stopped` | Le signal s'arrête | rien |
   | `Sounded` | Une enceinte le reçoit, et il repart par l'autre prise | la prise de sortie |
   | `Amplified` | Il sort des canaux de l'ampli | les canaux de `AmpRoutes` |
   | `Mixed` | Il traverse une table | la route de `MixerRoutes` |

   `SignalPassage` choisit avec un `switch` sans `default` sur `Device`. Les deux parcours font de même sur la réponse. Un appareil ou une réponse non traités ne compilent plus.
2. **Les deux parcours restent séparés.** `SignalFlow` entre une seule fois dans chaque prise et donne un verdict par enceinte. `MixPaths` suit chaque chemin possible, avec des plafonds. Les fusionner mélangerait deux questions différentes.
3. **Le graphe ne connaît plus le signal.** `flow`, `systemFlow` et `paths` quittent `CableSystems` pour une classe `Signals`, construite avec un `CableGraph`. Les parcours lisent le graphe par ses méthodes publiques (`device`, `at`, `systems().table`), jamais par `CableStore`. `MixerRoutes.tableOf` rejoint `CableSystems`.
4. **Les autres choix à plusieurs branches** sur le type d'appareil deviennent des `switch` sans `default`, à commencer par `SocketSpots.of`. Une question simple (« est-ce un lecteur ? ») garde `isPlayer()`.
5. **La première sortie d'un ampli** (`OUTPUT_A = 2`), recopiée dans cinq classes, devient une constante publique de `Device.Amplifier`.
6. **Un appareil inconnu du graphe** continue d'être traversé comme une enceinte à deux prises. Cette règle n'est plus écrite qu'à un endroit, dans `SignalPassage`.

### Étape 2 : `refactor/cable-packages`

Uniquement des déplacements, des imports et des visibilités. Chaque test suit sa classe.

| Package | Classes |
|---|---|
| `cable.device` | `DevicePos`, `Facing4`, `SocketRef`, `Device`, `MixerModel`, `MixerTables`, `SocketSpots`, `CableEnd` |
| `cable.clip` | `Clip`, `ClipFace`, `ClipHit`, `ClipPose`, `ClipLoss`, `CableSpans`, `Segment`, `LooseCable`, `Lay`, `Cut`, `CableCuts`, `CableDrop`, `CableSettle`, `Removal` |
| `cable.shape` | `CableCurve`, `CableTube`, `ClippedCurve`, `LooseTail`, `AimPick`, `LineBudget` |
| `cable.graph` | `CableGraph`, `CableStore`, `CableSystems`, `CableClips`, `ClipCover`, `ClipEdits`, `ConnectRules`, `ConnectResult`, `CableLimits`, `DeviceEdits`, `DeviceMoves`, `LayEdits`, `LooseCables`, `LooseAim`, `SavedCables`, `SourceZones` |
| `cable.signal` | `Signals`, `SignalPassage`, `SignalFlow`, `Flow`, `Fed`, `Mute`, `AmpRoutes`, `AmpLoads`, `MixerRoutes`, `MixPath`, `MixPaths`, `RoutedPath`, `Hop`, `HopOut`, `SpeakerPlace` |
| `cable.network` | `NetworkFocus`, `NetworkPalette`, `NetworkSnapshot`, `NetworkSummaryText`, `WireTrace`, `ChainPlace` |

Les dépendances vont toujours vers le bas, sans cycle :

```
network → signal → graph → shape → clip → device
```

Un package peut aussi sauter des niveaux (`signal` utilise `device`). Ce découpage a été simulé sur les dépendances actuelles : le seul cycle restant est celui que l'étape 1 supprime. `CableStore` reste visible dans `cable.graph` seulement. `CableCuts` devient public, car `cable.graph` s'en sert.

## Ce qui reste en place

- `core.amp` (calculs de puissance) et `core.mixer` (réglages d'une table) ne bougent pas. `MixerModel` reste avec `Device` : il numérote les prises, et `core.mixer` dépend déjà de `cable`.
- `core.sockets` (panneau des prises) est déjà séparé et utilise déjà des `switch` complets.

## Hors périmètre

- Tout changement de son, d'affichage, de sauvegarde ou de format réseau.
- Le rangement de `world.cable`.
- La fusion des deux parcours.

## Tests

- **Avant l'étape 1**, un test compare les deux parcours sur plusieurs graphes : enceintes en chaîne, ampli dans ses trois modes, ampli éteint ou en protection, table, Aux, Matrice, deux tables, boucle. Il vérifie :
  - que toute enceinte qui joue a au moins un chemin ;
  - que toute enceinte qui a un chemin est connue de `Flow`, qu'elle joue ou soit muette.

  Il est vert après la correction de la PR 45 et le reste pendant tout le refactor.
- `SignalPassage` a son test : chaque appareil, avec un signal ligne puis amplifié.
- Les tests du signal qui remplissent `CableStore` à la main passent par `CableGraph`.
- Les autres tests JUnit et les GameTests ne changent pas, hors imports et appels déplacés vers `Signals`.
- La règle ArchUnit contre les cycles couvre déjà les sous-packages de `core`.
- `./gradlew build` et `./gradlew codeQuality` verts sur chaque branche.

## Risques

- **Imports :** environ 175 fichiers importent `core.cable`. L'étape 2 sera une grosse PR, mais sans logique.
- **Corrections plus bas dans la pile :** après l'étape 2, une correction de `cable` faite dans les PR 45 à 53 remontera avec des fichiers déplacés. Git suit en général les renommages, mais les imports peuvent entrer en conflit. L'étape 2 se fait donc le plus tard possible.
- **En jeu :** à vérifier après l'étape 1 : un lecteur en direct, un ampli, une table avec Aux, et le testeur réseau.

## Ordre

1. Correction des deux bugs dans `feat/mixer-settings` (PR 45), remontée jusqu'à la PR 53 : fait.
2. `refactor/signal-path` : fait, en local.
3. `refactor/cable-packages` : fait, en local. Les tests des autres packages remplissent un graphe par `GraphFixture` (sources de test de `cable.graph`), et `NetworkSnapshot` place les prises avec `SocketSpots` : `CableStore` reste caché.
