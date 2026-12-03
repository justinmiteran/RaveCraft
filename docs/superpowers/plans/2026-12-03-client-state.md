# Chantier 7a : l'état du client — plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** plus aucun état `static` modifiable dans le client ni dans les quatre crochets de `src/main` : l'état vit dans `ClientParts` (le jeu) et `SessionParts` (la connexion).

**Architecture:** deux mixins créent les deux objets (`Minecraft`, `ClientPacketListener`), un troisième fait de `ClientLevel` le point d'accès du code commun (`ClientSide`). Les classes à état deviennent des classes d'instance tenues par l'un des deux objets, sans être découpées. `ClientEvents` est le seul à s'inscrire aux événements de tick et de connexion.

**Tech Stack:** Java 25, Fabric 26.3 (noms Mojang), Mixin, JUnit 5, GameTests Fabric.

**Spec:** [docs/superpowers/specs/2026-12-03-client-state-design.md](../specs/2026-12-03-client-state-design.md), sections « Décision » et « Sous-chantiers » (7a).

## Global Constraints

- Aucun changement de comportement, de son ni de rendu. Tests JUnit et GameTests verts, assertions inchangées (seuls les appels changent).
- `src/main` n'importe jamais `net.minecraft.client` ni `com.ravecraft.mod.client` (ArchUnit).
- Pas de champ `static` modifiable, y compris ceux que l'outil ne voit pas (objets à état en `static final` : `Countdown`, `SessionRoster`, `OcclusionRota`, `PathCapture`, `RetryCooldown`, tableaux, `TrackInfoCache`, `HoverDwell`, `SingleFlight`, `GroupPatterns`).
- Les valeurs publiées d'un fil à l'autre restent `volatile` (champs d'instance).
- Seuils : couplage ≤ 20, fan-out ≤ 20, 400 lignes, 25 méthodes, pas de `GodClass` — dans les classes **créées** par ce plan. Les grosses classes existantes (schedulers, renderers, `SpeakerScreen`) peuvent rester au-dessus : 7b et 7c les découpent. Elles ne doivent pas gagner de nouvelle violation d'un autre type.
- Javadoc, CRLF, commits en anglais sans attribution.
- Vérification : `./gradlew build` vert et `./gradlew codeQuality --continue` ; à la fin, `StaticNonFinalField` et `StaticMutableCollection` à zéro.
- Ne jamais lire `ClientParts` ni `SessionParts` pendant `onInitializeClient` : les inscriptions résolvent les objets au moment de l'événement.

## Review Focus

1. Quitter un monde puis en rejoindre un autre : aucun son, aucune enceinte, aucun câble en cours, aucune vue réseau, aucun toast, aucun réglage acoustique ne reste de la partie précédente.
2. Ordre des ticks de fin de client conservé : `LocalPlayback` → `ReceivedStreams` → `NowPlayingToasts` → `AcousticRenderer` → `OcclusionScheduler` → `ReverbScheduler` → `OpenSpeakerKey` → `SpeakerMeshRefresh` → `ClientNetworkView` (l'ordre d'inscription actuel ; la réverbération lit l'occlusion du même tick).
3. Le moteur audio survit à un rechargement des ressources (F3+T) et au changement de périphérique son : `SoundEngineMixin` atteint le même `AcousticRenderer`.
4. Un clic avec un câble en main, sur le client, rend le même résultat (`SUCCESS`/`PASS`) qu'avant : câble commencé, clip visé, bout libre visé, bloc couvert par un clip.
5. Ouvrir l'écran d'une enceinte (bloc, objet en main, touche) ; une machine allumée joue sa boucle et l'arrête à la déconnexion.

Couverture : `CableClipGestureGameTest` (point 4), les GameTests d'enceintes et de machines côté serveur ; points 1, 2, 3 et 5 en jeu (`runClient`, tâche 7).

---

### Task 1: Les deux objets et `ClientEvents`

**Files:**
- Create: `client/ClientParts.java`, `client/SessionParts.java`, `client/ModClient.java`, `client/ModConnection.java`, `client/ClientEvents.java`, `client/mixin/MinecraftMixin.java`, `client/mixin/ClientPacketListenerMixin.java`
- Modify: `src/client/resources/ravecraft.client.mixins.json`, `client/RaveCraftClient.java`

**Interfaces:**
- Produces:
  - `interface ModClient { ClientParts ravecraft$parts(); }`, implémentée par `MinecraftMixin`, qui crée `ClientParts` en **initialiseur de champ** (`@Unique private final ClientParts ravecraft$parts = new ClientParts();`) : il existe avant les rechargements de ressources lancés par le constructeur. Le constructeur de `ClientParts` ne touche pas à `Minecraft`.
  - `static ClientParts ClientParts.of(Minecraft minecraft)`.
  - `interface ModConnection { SessionParts ravecraft$session(); }`, implémentée par `ClientPacketListenerMixin`, qui crée `SessionParts` au `TAIL` de `<init>`.
  - `static SessionParts SessionParts.of(ClientPacketListener connection)` ; `static Optional<SessionParts> SessionParts.current(Minecraft minecraft)` (vide quand `getConnection()` est nul).
  - `void SessionParts.close()` : libère ce qui tient des ressources (rempli par la tâche 2).
  - `final class ClientEvents { static void register(); }` : inscrit `END_CLIENT_TICK` et `DISCONNECT` une fois, et relaie dans l'ordre du Review Focus 2 ; `DISCONNECT` appelle `SessionParts.of(handler).close()`.

- [ ] **Step 1:** créer les classes et les mixins ; déclarer `MinecraftMixin` et `ClientPacketListenerMixin` dans `ravecraft.client.mixins.json` ; `RaveCraftClient` appelle `ClientEvents.register()` (aucune inscription déplacée encore : `ClientEvents` relaie vers les méthodes statiques existantes, dans l'ordre actuel, et les classes retirent leurs propres `register(...)` d'événements de tick et de connexion).
- [ ] **Step 2:** `./gradlew build` → vert, 369 tests. `./gradlew codeQuality --continue` → aucune violation dans les classes créées.
- [ ] **Step 3:** commit `Hold the client state in the game and in the connection`.

### Task 2: L'état de la connexion dans `SessionParts`

**Files:**
- Modify: `audio/ClientSpeakerHosts`, `audio/render/ClientStreamOutputs`, `audio/LocalPlayback`, `audio/stream/ReceivedStreams`, `audio/stream/NowPlayingToasts`, `audio/MachineLoopSounds`, `render/ClientNetworkView`, `render/ClientPendingCables`, `render/SpeakerMeshRefresh`, `screen/SpeakerStates`, `audio/render/AcousticSettingsClient`, `audio/stream/ClientRelay`, `audio/stream/StreamEmitter`, les écrans et widgets qui appellent `SpeakerStates` ou `LocalPlayback` (`SpeakerScreen`, `ControlRow`, `LibraryTree`, `PlayerBand`, `QueuePanel`, `VolumeSlider`), `SpeakerTooltip`, `client/SessionParts`, `client/ClientEvents`.

**Interfaces:**
- Consumes: `SessionParts.of(connection)`, `SessionParts.current(minecraft)` (tâche 1).
- Produces:
  - `SessionParts` tient une instance de chaque classe listée, accessibles par `hosts()`, `streamOutputs()`, `localPlayback()`, `receivedStreams()`, `toasts()`, `machineLoops()`, `networkView()`, `pendingCables()`, `meshRefresh()`, `speakerStates()`, `settings()` (`AcousticSettingsClient`).
  - `SessionParts.close()` : `localPlayback().stopAll()`, `receivedStreams().endAll()`, `machineLoops().stopAll()` ; plus aucun `clear()` à la déconnexion ailleurs.
  - `audio.render.StreamHosts` (interface du paquet `audio.render`) : `Optional<SpeakerHostPayload> host(UUID)`, `@Nullable Vec3 position(UUID, Level)`, `Optional<StreamOutputsPayload> outputs(UUID)`. `SessionParts` en fournit une (`streamHosts()`), passée à `AcousticRenderer.attach(...)` et gardée par `RenderSession` ; `AcousticDebugInfo` la lit par la session attachée.
  - Les récepteurs de `ClientRelay` résolvent `SessionParts.of(context.client().getConnection())` ; `SpeakerScreen` reçoit `SessionParts` à sa construction et la passe à ses widgets.
  - Les lecteurs de `AcousticSettingsClient.get()` côté moteur (`AudioWorker`, `OcclusionScheduler`, `ReverbScheduler`, `RenderOutput`, `AcousticDebugInfo`) lisent `SessionParts.current(Minecraft.getInstance()).map(s -> s.settings().get()).orElse(AcousticSettings.DEFAULT)` à travers un seul point, `audio.render.ActiveSettings.get()` (temporaire : la tâche 4 le remplace par un champ du moteur).

- [ ] **Step 1:** convertir les classes une par une (champs `static` → champs d'instance `final` ou non, méthodes statiques → méthodes d'instance), en commençant par celles sans dépendance (`ClientStreamOutputs`, `ClientSpeakerHosts`, `AcousticSettingsClient`, `SpeakerStates`, `ClientNetworkView`, `ClientPendingCables`, `SpeakerMeshRefresh`, `MachineLoopSounds`), puis `NowPlayingToasts`, `ReceivedStreams`, `LocalPlayback`. Compiler après chaque classe (`./gradlew compileClientJava -q`).
- [ ] **Step 2:** `ClientEvents` relaie les ticks à `SessionParts.current(client)` quand il y en a un, toujours dans l'ordre du Review Focus 2.
- [ ] **Step 3:** `./gradlew build` → vert, 369 tests. `codeQuality` : plus aucune violation d'état statique dans ces classes ; aucune nouvelle violation d'un autre type.
- [ ] **Step 4:** commit `Move the connection state into the session`.

### Task 3: Le code commun joint le client par `ClientLevel`

**Files:**
- Create: `src/main/.../world/ClientSide.java`, `src/main/.../world/ModClientLevel.java`, `src/main/.../block/SpeakerScreens.java`, `src/main/.../block/MachineLoops.java`, `src/main/.../world/cable/LocalCables.java`, `client/LocalClientSide.java`, `client/mixin/ClientLevelMixin.java`
- Modify: `block/SpeakerPlacement`, `item/SpeakerItem`, `block/MachineSounds`, `item/AudioCableItem`, `world/cable/ClipGuard`, `world/cable/HandClipGesture`, `blockentity/CableDevice`, `world/cable/LocalCableClips`, `client/render/ClientPendingCables`, `client/audio/MachineLoopSounds`, `client/RaveCraftClient`, `ravecraft.client.mixins.json`, `src/gametest/.../CableClipGestureGameTest.java`
- Delete: `block/SpeakerScreenOpener.java`, `world/cable/LocalCableStart.java`

**Interfaces:**
- Produces:
  - `interface ClientSide { SpeakerScreens speakerScreens(); MachineLoops machineLoops(); LocalCables localCables(); static ClientSide of(Level level); ClientSide NONE; }` — `of` rend `NONE` quand `level` n'implémente pas `ModClientLevel`.
  - `interface ModClientLevel { ClientSide ravecraft$side(); }`, implémentée par `ClientLevelMixin` (`@Shadow` du champ `connection`), qui rend un `LocalClientSide` bâti sur `ClientParts.of(Minecraft.getInstance())` et `SessionParts.of(connection)`.
  - `@FunctionalInterface interface SpeakerScreens { void open(UUID speakerId, Component title); }`.
  - `@FunctionalInterface interface MachineLoops { void working(Level level, BlockPos pos, MachineBlock machine); }` ; `MachineSounds` garde seulement `clientTick`, qui appelle `ClientSide.of(level).machineLoops().working(...)`.
  - `interface LocalCables { boolean started(Player player, int color); void received(DevicePos device, List<CableView> views); boolean near(BlockPos host, Direction face, Vec3 hit); boolean nearLooseEnd(BlockGetter level, Vec3 hit); boolean covers(BlockPos cell); }`. `LocalCableClips` devient une classe d'instance (mêmes méthodes, sans `static`), tenue par `SessionParts` ; l'implémentation client de `LocalCables` combine `LocalCableClips` et `ClientPendingCables.started`.
  - `AudioCableItem` : la décision du clic client sort dans `public static InteractionResult clientClick(Player player, UseOnContext context, LocalCables cables)` (même paquet que l'objet), que `useOn` appelle avec `ClientSide.of(context.getLevel()).localCables()`.

- [ ] **Step 1 (rouge):** dans `CableClipGestureGameTest.aClientClipClickLeavesTheOtherHandAlone`, remplacer `LocalCableStart.set/reset` par deux appels à `AudioCableItem.clientClick(player, click, cables)` : un `LocalCables` dont `started` rend `false` → `PASS`, puis un dont `started` rend `true` pour ce joueur et `Segment.NO_COLOR` → `SUCCESS` (même texte d'assertion). `./gradlew compileGametestJava` → échoue : `clientClick` et `LocalCables` n'existent pas.
- [ ] **Step 2:** créer les interfaces, `ClientLevelMixin`, `LocalClientSide` ; brancher les appelants ; supprimer `SpeakerScreenOpener` et `LocalCableStart` ; retirer `MachineSounds.install` et `MachineSounds.Player`.
- [ ] **Step 3:** `./gradlew build` → vert, 369 tests (le GameTest du step 1 passe). `codeQuality` : plus de violation dans les quatre classes de `src/main` ; ArchUnit vert.
- [ ] **Step 4:** commit `Reach the client from common code through its level`.

### Task 4: Le moteur audio dans `ClientParts`

**Files:**
- Create: `audio/render/Acoustics.java`
- Modify: `audio/render/AcousticRenderer`, `OcclusionScheduler`, `ReverbScheduler`, `SpeakerRadiation`, `AcousticDebugInfo`, `SoundViewSnapshots`, `AudioWorker`, `RenderSession`, `RenderOutput`, `ActiveSettings` (supprimé), les autres lecteurs de ces classes (`grep -rln "AcousticRenderer\.\|OcclusionScheduler\.\|ReverbScheduler\.\|SpeakerRadiation\.\|SoundViewSnapshots\." src/client`), `client/mixin/SoundEngineMixin`, `client/ClientParts`, `client/ClientEvents`, `debug/*`.

**Interfaces:**
- Produces:
  - `Acoustics` (public, `audio.render`) tient `renderer()`, `occlusion()`, `reverb()`, `radiation()`, `debugInfo()`, `snapshots()` ; créé par `ClientParts`, accessible par `ClientParts.acoustics()`.
  - Chaque classe listée devient une classe d'instance ; elles se trouvent par `Acoustics`, reçu au constructeur. `AudioWorker` reçoit son `AcousticRenderer` au constructeur.
  - `AcousticRenderer.settings(AcousticSettings)` : `ClientEvents` y publie, à chaque tick, les réglages de la session courante (ou `DEFAULT`) ; les lecteurs du moteur lisent ce champ `volatile`. `ActiveSettings` disparaît.
  - `SoundEngineMixin` appelle `ClientParts.of(Minecraft.getInstance()).acoustics().renderer().onEngineStarted()` (et les autres crochets).
  - `SpeakerRadiation` garde son exécuteur dans l'instance ; `GROUPS` devient un champ d'instance.

- [ ] **Step 1:** convertir `SoundViewSnapshots`, `SpeakerRadiation`, `AcousticDebugInfo`, puis `AcousticRenderer` et `AudioWorker`, puis `OcclusionScheduler` et `ReverbScheduler` (tableaux et `RetryCooldown` compris). Compiler après chaque classe.
- [ ] **Step 2:** `./gradlew build` → vert, 369 tests. `codeQuality` : plus de violation d'état statique dans `audio.render` ; les violations de taille de `ReverbScheduler`, `OcclusionScheduler`, `AudioWorker`, `RenderSession` et `AcousticRenderer` peuvent rester (7b) mais n'augmentent pas de plus de deux classes de couplage ou de fan-out chacune — au-delà, sortir l'accès à `Acoustics` dans un champ unique plutôt que plusieurs.
- [ ] **Step 3:** commit `Move the audio engine state into the client parts`.

### Task 5: La bibliothèque dans `ClientParts`

**Files:**
- Create: `library/Library.java`
- Modify: `library/LibraryIndexStore`, `library/LibraryFoldersStore`, `audio/TrackTableStore`, `library/WindowsFolderDialog`, `library/FolderPicker`, `library/TrackInfos`, leurs appelants (`grep -rln "LibraryIndexStore\.\|LibraryFoldersStore\.\|TrackTableStore\.\|WindowsFolderDialog\.\|FolderPicker\.\|TrackInfos\." src/client`), `client/ClientParts`.

**Interfaces:**
- Produces: `Library` tient `index()`, `folders()`, `trackTable()`, `folderDialog()`, `folderPicker()`, `trackInfos()` ; accessible par `ClientParts.library()`. Les écrans la reçoivent à leur construction. `TrackTableStore.register()` devient une inscription faite par `ClientEvents` (ou par `RaveCraftClient` si c'est une inscription vanilla) qui résout `Library` à l'événement.

- [ ] **Step 1:** convertir les six classes ; compiler.
- [ ] **Step 2:** `./gradlew build` → vert, 369 tests (`LibraryFolders*Test`, `LibraryIndex*Test` inchangés). `codeQuality` : plus de violation d'état statique dans `library` et `TrackTableStore`.
- [ ] **Step 3:** commit `Move the library state into the client parts`.

### Task 6: Le reste de l'état statique

**Files:**
- Modify: `item/property/HasGrille`, `item/property/SpeakerPowered`, `datagen/RaveCraftDataGenerator`, `render/NetworkViewRenderer`, `debug/SoundViewRenderer`, `render/PendingCableRenderer`, `screen/SpeakerScreen`, `client/ClientParts`, `client/RaveCraftClient`.

**Interfaces:**
- Produces:
  - `HasGrille.register()` et `SpeakerPowered.register()` sans garde : le datagen et le client tournent dans des processus distincts, chacun appelle `register()` une fois.
  - `NetworkViewRenderer`, `SoundViewRenderer`, `PendingCableRenderer` : instances créées une fois par `RaveCraftClient`, inscrites par une méthode d'instance `register()` ; leurs champs `static` modifiables deviennent des champs d'instance.
  - `ClientParts.screenPreferences()` : `ScreenPreferences` avec `boolean flatView()` / `void flatView(boolean)` ; `SpeakerScreen` le lit à la construction et l'écrit au changement.

- [ ] **Step 1:** convertir ; compiler.
- [ ] **Step 2:** `./gradlew build` → vert, 369 tests, sortie du datagen identique (`diff -r src/main/generated <copie d'avant>`). `codeQuality` : `StaticNonFinalField` et `StaticMutableCollection` à zéro ; `grep -rn "private static [^f]\|static final .*= new \(HashMap\|ArrayList\|LinkedHashMap\|HashSet\|ArrayDeque\|Countdown\|SessionRoster\)" src/client src/main` ne trouve plus d'état.
- [ ] **Step 3:** commit `Remove the remaining client static state`.

### Task 7: Bilan 7a et vérification en jeu

- [ ] **Step 1:** `./gradlew build` et `./gradlew codeQuality --continue` ; décompte. Attendu : plus que les violations de taille des classes de 7b et 7c.
- [ ] **Step 2:** ligne « 7a » au tableau « Avancement » de la spec des règles, nouveau décompte ; rulings dans la section « Décisions » de la spec du chantier 7.
- [ ] **Step 3:** commit `Record the progress of the client state`.
- [ ] **Step 4:** demander à l'utilisateur la vérification en jeu (`runClient`), points 1, 2, 3 et 5 du Review Focus.
