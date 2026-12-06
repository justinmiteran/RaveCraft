# Chantier 7 : l'état et les grosses classes du client

Septième et dernier chantier de la mise en conformité ([2026-12-02-java-dev-rules-design.md](2026-12-02-java-dev-rules-design.md), section 4). Le chantier 5 a mis l'état du serveur dans `ServerParts` ; le chantier 6 a découpé les grosses classes de `src/main`. Il reste le client.

## But

`codeQuality` passe à zéro violation. Le comportement du mod ne change pas.

## Violations de départ (après le chantier 6)

131 violations, toutes dans le client ou à son service :

- **État statique** (`StaticNonFinalField` 78, `StaticMutableCollection` 28), dans 35 classes :
  - audio : `ReverbScheduler` (30 champs), `OcclusionScheduler` (19), `AcousticRenderer` (14), `LocalPlayback` (7), `NowPlayingToasts` (3), `SoundViewSnapshots` (2), `AcousticDebugInfo`, `AcousticSettingsClient`, `ClientSpeakerHosts`, `ClientStreamOutputs`, `MachineLoopSounds`, `ReceivedStreams`, `SpeakerRadiation`, `TrackTableStore` ;
  - bibliothèque : `WindowsFolderDialog` (3), `LibraryFoldersStore` (2), `LibraryIndexStore` ;
  - rendu et écrans : `NetworkViewRenderer` (5), `SoundViewRenderer`, `PendingCableRenderer`, `ClientNetworkView`, `ClientPendingCables`, `SpeakerStates`, `SpeakerScreen`, `HasGrille`, `SpeakerPowered` ;
  - dans `src/main`, au service du client : `SpeakerScreenOpener`, `MachineSounds`, `LocalCableStart`, `LocalCableClips`.
- **Grosses classes** (couplage, fan-out, `GodClass`, longueur, méthodes) :

| Classe | Lignes | Violations |
|---|---|---|
| `audio.render.ReverbScheduler` | 459 | GodClass, Coupling, FanOut, FileLength |
| `render.CableMesh` | 417 | GodClass, FileLength |
| `screen.SpeakerScreen` | 401 | GodClass, Coupling, FanOut, FileLength |
| `audio.render.AudioWorker` | 386 | GodClass, Coupling |
| `debug.SoundViewRenderer` | 354 | GodClass |
| `audio.render.RenderSession` | 347 | Coupling, FanOut |
| `audio.render.OcclusionScheduler` | 343 | Coupling |
| `screen.widget.RowList` | 315 | GodClass, TooManyMethods |
| `screen.FoldersPopup` | 306 | FanOut |
| `render.NetworkViewRenderer` | 305 | GodClass, Coupling, FanOut |
| `audio.render.AcousticRenderer` | 271 | TooManyMethods |
| `render.CableRenderer` | 243 | Coupling, FanOut |

## Décision : deux objets, l'un pour le jeu, l'autre par connexion (option A)

Comme `ServerParts` au chantier 5, l'état vit dans des objets portés par des objets de Minecraft, créés par mixin et jetés avec eux :

- **`client.ClientParts`**, créé à la fin du constructeur de `Minecraft` (mixin `MinecraftMixin`, interface `ModClient`), vit autant que le jeu. Il tient ce qui survit à une connexion :
  - `acoustics()` : le moteur audio et ses ordonnanceurs (`AcousticRenderer`, `OcclusionScheduler`, `ReverbScheduler`, `SpeakerRadiation`, `AcousticDebugInfo`, `SoundViewSnapshots`), dont le cycle de vie suit déjà celui du moteur son vanilla (`SoundEngineMixin`) ;
  - `library()` : `LibraryIndexStore`, `LibraryFoldersStore`, `TrackTableStore`, `WindowsFolderDialog` ;
  - les préférences d'écran, aujourd'hui `SpeakerScreen.flatView`.
  
  Accès : `ClientParts.of(minecraft)`.
- **`client.SessionParts`**, créé à la fin du constructeur de `ClientPacketListener` (mixin `ClientPacketListenerMixin`, interface `ModConnection`), vit autant que la connexion. Il tient ce que le serveur a dit et ce qui joue pendant la partie : `ClientSpeakerHosts`, `ClientStreamOutputs`, `LocalPlayback`, `ReceivedStreams`, `NowPlayingToasts`, `MachineLoopSounds`, `ClientNetworkView`, `ClientPendingCables`, `LocalCableClips`, `SpeakerStates`, `AcousticSettingsClient`. Accès : `SessionParts.of(connection)`, et `SessionParts.current(minecraft)` qui rend un `Optional` (vide hors connexion).

Chaque classe listée devient une classe d'instance ; ses champs `static` deviennent des champs d'instance. Les classes d'un même objet se trouvent par lui, reçu au constructeur.

### Fin de connexion

Les remises à zéro sur `DISCONNECT` qui ne font que vider des collections disparaissent : l'objet est jeté avec la connexion. Reste `SessionParts.close()`, appelé à la déconnexion, pour ce qui tient des ressources : arrêter les flux reçus et locaux, détacher leurs sessions du moteur audio, arrêter les boucles des machines. Le moteur audio (`ClientParts`) ne garde aucune référence à une `SessionParts` jetée : `RenderSession` lit les hôtes et les sorties de la connexion à travers une petite interface passée à `attach`, et `close()` détache toutes les sessions.

### Un seul point d'enregistrement des événements

Les inscriptions à `ClientTickEvents` et `ClientPlayConnectionEvents`, aujourd'hui dispersées dans une douzaine de classes, passent dans `client.ClientEvents`, qui les relaie aux objets du jeu et de la connexion courante. `RaveCraftClient` ne garde que les enregistrements vanilla (écrans, rendus de block entities, couleurs, touches).

### Le code commun joint le client sans l'importer

Les quatre crochets statiques de `src/main` disparaissent. Le code commun (blocs, objets, `world.cable`) n'a sous la main qu'un `Level` ou un `Player`. Un mixin client sur `ClientLevel` lui fait implémenter `world.ClientSide`, une interface de `src/main` qui donne trois petites interfaces, une par besoin :

- `block.SpeakerScreens` : ouvrir l'écran d'une enceinte (remplace `SpeakerScreenOpener`) ;
- `block.MachineLoops` : jouer la boucle d'une machine qui travaille (remplace l'installation de `MachineSounds.Player` ; `MachineSounds.clientTick` reste le ticker, sans état) ;
- `world.cable.LocalCables` : le câble que le joueur a commencé et les clips connus près d'un clic (remplace `LocalCableStart` et l'accès à `LocalCableClips`).

`ClientSide.of(level)` rend une implémentation vide quand le niveau n'est pas un niveau client (serveur dédié, GameTests), comme les crochets d'aujourd'hui. `LocalCableClips` reste dans `world.cable` (il calcule avec `CableView`), en classe d'instance tenue par `SessionParts`.

### Le reste de l'état statique

- `HasGrille.registered` et `SpeakerPowered.registered` gardent une inscription contre un second appel : `register()` n'est appelé qu'une fois, par `RaveCraftClient`, la garde disparaît.
- `NetworkViewRenderer`, `SoundViewRenderer` et `PendingCableRenderer` deviennent des instances créées une fois par `RaveCraftClient` et inscrites sur l'événement de rendu ; leurs caches de trame et leurs dates de dernier avertissement deviennent des champs d'instance.

## Sous-chantiers

Comme le chantier 6, trois plans successifs, chacun livré vert :

- **7a, état** : `ClientParts`, `SessionParts`, `ClientEvents`, `ClientSide` et les quatre classes de `src/main`. Les classes passent en instances sans être découpées, sauf si c'est nécessaire pour passer sous les seuils. Fin de 7a : plus aucune violation `StaticNonFinalField` ni `StaticMutableCollection`.
- **7b, audio** : `ReverbScheduler`, `OcclusionScheduler`, `AudioWorker`, `RenderSession`, `AcousticRenderer`. Leurs décisions (choix des sondes de salle à relancer, rotation des traces d'occlusion, attribution des sources aux sorties les plus fortes, rampes de gain…) sortent dans `core.acoustics` avec leurs tests JUnit ; ce qui reste côté client parle à OpenAL ou au monde.
- **7c, écrans et rendu** : `SpeakerScreen`, `RowList`, `FoldersPopup`, `SoundViewRenderer`, `NetworkViewRenderer`, `CableRenderer`, `CableMesh`. La géométrie pure (courbes, maillage des câbles) sort dans `core` avec ses tests quand elle ne dépend pas de Minecraft.

Les noms des classes issues des découpages de 7b et 7c sont fixés par leurs plans, après lecture du code.

## Règles communes

Celles du chantier 6 : découper par responsabilité ; comportement constant ; points d'entrée stables quand c'est possible ; décisions testables vers `core` ; pas de statique modifiable ; contrat vanilla respecté (écrans, widgets, rendus de block entities gardent leurs surcharges et leurs appels à `super`).

Propre au client :

- **Fils d'exécution** : le moteur audio publie des valeurs `volatile` lues par son fil (`AudioWorker`). Elles restent `volatile`, en champs d'instance ; aucun découpage ne fait passer une donnée d'un fil à l'autre sans cette publication.
- **Vérification en jeu** : les GameTests ne lancent pas de client. Chaque sous-chantier se termine par une vérification en jeu (`runClient`) faite par l'utilisateur : rejoindre un monde, jouer un morceau sur une enceinte et sur un système lié, poser et retirer un câble, ouvrir l'écran d'une enceinte et la bibliothèque, quitter le monde puis en rejoindre un autre (rien ne doit rester de la partie précédente).

## Hors périmètre

- Les changements de comportement, de rendu ou de son.
- Les règles elles-mêmes : si un seuil se révèle faux pour tout le client, on le dit et on le change dans la config, pas fichier par fichier.

## Tests

- Les tests JUnit et les GameTests restent verts sans changer ce qu'ils vérifient.
- Chaque décision qui sort dans `core` a son test JUnit, écrit avant le déplacement (rouge sur une méthode absente, puis vert).
- Les GameTests qui touchent aux crochets (`LocalCableStart`, clips connus, ouverture de l'écran) passent par `ClientSide.of(level)` : sur le serveur de test, l'implémentation vide donne le même résultat qu'aujourd'hui.

## Résultat attendu

- `./gradlew codeQuality` vert, sans aucune violation : la mise en conformité est terminée, le texte « Le code existant ne respecte pas encore toutes ces règles » sort de `CLAUDE.md`.
- `./gradlew build` vert.

## Décisions

- **Deux objets plutôt qu'un** (option A, choisie par l'utilisateur) : l'état d'une connexion est séparé de celui du jeu, les remises à zéro disparaissent. Coût si c'est faux : un mixin et une interface de plus.
- **Le code commun passe par `ClientLevel`** plutôt que par un crochet statique installé au démarrage : `src/main` n'importe toujours pas le client, et il n'y a plus d'état statique. Coût si c'est faux : un `instanceof` par appel, sur des chemins froids (clic, ouverture d'écran, tick d'une machine allumée).
- **`LocalCableClips` reste dans `src/main`** : son calcul (un clic tombe-t-il sur un clip ?) est celui du serveur, il doit rester à côté.

- **Le moteur audio reçoit ce qu'il utilise** : `AcousticRenderer(SpeakerRadiation)`, `AudioWorker(renderer, radiation)` ; les ordonnanceurs et `AcousticDebugInfo` reçoivent `Acoustics` (des paramètres plus étroits dépassaient la limite de fan-out). Ce que le renderer publie pour le fil audio sort dans `ListenerState` et `AudioThreadStats`, sinon il dépassait `TooManyMethods` et le couplage. Coût si c'est faux : deux petites classes à refondre.
- **Les réglages passent par le tick** : `ClientEvents` publie à chaque tick les réglages de la connexion (ou les défauts hors partie) dans le renderer, avant les ordonnanceurs ; `RenderSession.refresh(level, settings)` les garde. L'infobulle des enceintes lit les réglages publiés, comme l'ancien `ActiveSettings`. Coût si c'est faux : un tick de retard après un changement de réglages.
- **Un seul tick de session** : lecture locale, flux reçus, toasts, puis le moteur, puis le maillage et la vue réseau, dans l'ordre d'avant. Seule la touche d'ouverture de l'écran (`OpenSpeakerKey`, son propre tick) passe désormais après eux ; ils ne partagent aucun état.
- **La session se ferme quand sa connexion quitte son niveau** (`ClientPacketListener.clearLevel`, appelé à la déconnexion et au retour en configuration d'un proxy qui change de serveur), sur le fil client, une seule fois. L'événement Fabric `DISCONNECT` n'est plus écouté : il tourne sur le fil réseau et ne voit pas la reconfiguration.
- **`LocalCables` a des méthodes par défaut** (« aucun câble connu ») et `LocalCables.NONE` ; `ClientPendingCables` garde les clips de la connexion, qui meurent avec elle.
- **Records pour tenir à six paramètres** : `QueueTarget` (enceinte, états, lecture) et `IndexedSource` (source, index, infos des pistes) pour `LibraryTree`.
- **`SpeakerScreen` reçoit `ClientParts`** et lit la vue à plat dans `ScreenPreferences` à sa construction ; `FoldersPopup` garde un seul champ `Library`.
- **Les renderers sont construits par `RaveCraftClient`** et ne lisent les parts qu'au rendu : on ne lit jamais `ClientParts` pendant `onInitializeClient`.
- **`HasGrille` et `SpeakerPowered` s'enregistrent sans garde** : `LateBoundIdMapper.put` lie le même id au même codec dans une `HashBiMap`, sans effet la deuxième fois ; sortie du datagen vérifiée identique.
- **7b : des aides de plus que le plan pour tenir le couplage.** `RenderSession` restait à 23-24 classes après les déplacements prévus : la conversion de la notice en groupes (`LinkedGroup.groupsOf`) et le placement d'une enceinte seule (`HostPointing.placeAlone`) sortent aussi. Coût si c'est faux : deux petites méthodes à remettre.
- **7b : `OcclusionTraceOps` reçoit `Acoustics`** plutôt que les réglages et les instantanés séparément, pour tenir à six paramètres ; les réglages sont relus une fois de plus par tick, sur le même fil.
- **7b : `ListenerSpace.measure` reçoit la grille** (le fluide autour de la tête s'y lit) et les deux espaces ont un `stop()` pour le tick qui échoue (une sonde interrompue repart de zéro).
- **7c : `RowList` se découpe plus que prévu.** `RowPress` et `RowScroll` ne suffisaient pas (31 méthodes, WMC 69) : le dessin des lignes sort dans `RowPainter` et le défilement (barre, molette, défilement automatique et sa cadence de 100 ms) dans `ListScrolling`. `RowList` garde son API `protected` ; ses sous-classes n'ont pas changé. Coût si c'est faux : deux petites classes client à refondre.
- **7c : la boîte de dialogue des dossiers ne regarde plus le mode du popup.** Toute sortie de l'attente abandonne la requête ou est le résultat lui-même, donc le compteur de requêtes de `FolderDialog` suffit.
- **7c : `SpeakerStates.watch(id, watching)`** envoie la surveillance de l'enceinte, à côté des commandes, pour tenir le fan-out de `SpeakerScreen` à 20.
- **7c : `OutputGain` passe dans `core.acoustics.radiation`.** Placé dans `occlusion` en 7b, il formait le cycle `occlusion → radiation → settings → occlusion`, que `corePackagesHaveNoCycles` refusait ; les comptes de 7b ne regardaient que Checkstyle et PMD.
- **Les helpers sans état restent statiques** : `SpeakerStates.send…`, `OcclusionScheduler.isAudible`, `TrackInfos.readNow`, `WindowsFolderDialog.supported`, lecture et écriture JSON.
