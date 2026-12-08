# Chantier 6b : découper les classes des câbles — plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** `CableNetwork`, `PendingCables`, `CableGesture`, `LooseCableGesture` et `CableCodecs` passent sous les seuils de `codeQuality` sans changer le comportement ni le format de sauvegarde.

**Architecture:** `CableNetwork` reste le `SavedData` d'un niveau et ses opérations sur le graphe ; l'index par chunk et les vues en sortent. Les gestes se coupent par geste (prise, clip, refus). Les règles pures (clé d'un refus) vont dans `core.cable`.

**Tech Stack:** Java 25, Fabric 26.3 (noms Mojang), JUnit 5, GameTests Fabric.

**Spec:** [docs/superpowers/specs/2026-12-02-game-classes-split-design.md](../specs/2026-12-02-game-classes-split-design.md), section 6b.

## Global Constraints

- Aucun changement de comportement : les GameTests et les tests JUnit restent verts, leurs assertions inchangées.
- Le format de sauvegarde des câbles (`ravecraft:cables`, `CableCodecs.GRAPH`) ne change pas d'un octet.
- Seuils : `CouplingBetweenObjects` ≤ 20, `ClassFanOutComplexity` ≤ 20, 400 lignes, 25 méthodes, pas de `GodClass`.
- Javadoc, CRLF, commits en anglais sans attribution, pas d'état `static` modifiable.
- `world` n'importe jamais `network` (ArchUnit).
- Vérification : `./gradlew build` vert et `./gradlew codeQuality --continue` sans violation dans les classes touchées.

## Review Focus

1. Une sauvegarde de câbles écrite avant le découpage se relit à l'identique (segments, clips, câbles libres, appareils).
2. Un chunk qui se décharge avec des câbles modifiés demande la sauvegarde ; un chunk rechargé renvoie ses appareils aux clients.
3. Chaque refus de connexion montre le même message qu'avant (`message.ravecraft.cable.<clé>`).
4. Un câble posé puis repris rembourse exactement ce qui a été payé (mode créatif : rien).
5. La vue d'un câble (prise proche, extrémité, couleur, sens) est identique pour un segment et pour un câble libre.

Le point 1 est vérifié par un test de relecture (`CableCodecsTest`, tâche 1) ; le point 3 par un test JUnit (tâche 3) ; les autres par les GameTests existants (`CableNetworkGameTest*`, `CableGestureGameTest*`, `LooseCableGameTest*`, `CableClipLimitGameTest`).

---

### Task 1: Filet de sécurité sur la sauvegarde, puis `CableGraphCodec`

**Files:**
- Test: `src/test/java/com/ravecraft/mod/world/cable/CableCodecsTest.java` et `CableNetworkGameTest` utilisent déjà `GRAPH` ; vérifier qu'un des deux encode puis décode un graphe complet (segment clipé, câble libre, deux appareils). Sinon, ajouter ce cas à `CableCodecsTest`.
- Create: `world/cable/CableGraphCodec.java`
- Modify: `world/cable/CableCodecs.java`, `world/cable/CableNetwork.java` (référence à `CableCodecs.GRAPH`)

**Interfaces:**
- `CableGraphCodec` (package-private, final) : `static final Codec<CableGraph> GRAPH`, le record `Placed`, `placed`, `restore`, `readable`, `warnIfUnreadable`.
- `CableCodecs` garde les codecs des valeurs (`Clip`, `Segment`, `LooseCable`, `SocketRef`, `Device`…), qu'utilise `CableGraphCodec`.

- [ ] **Step 1:** si le cas manque : un graphe avec deux appareils, un segment clipé, un câble libre ; `GRAPH.encodeStart(NbtOps.INSTANCE, graph)` puis `parse`, et comparer segments, clips, câbles libres et appareils au graphe d'origine.
- [ ] **Step 2:** `./gradlew test --tests '*CableCodecsTest'` → vert sur le code actuel (c'est un filet, il doit passer avant le découpage).
- [ ] **Step 3:** créer `CableGraphCodec`, y déplacer la restauration ; `CableNetwork.TYPE` utilise `CableGraphCodec.GRAPH`.
- [ ] **Step 4:** `./gradlew build` → vert ; `codeQuality` → `CableCodecs` sous 20 de couplage.
- [ ] **Step 5:** commit `Split the cable graph codec from the value codecs`.

### Task 2: `CableNetwork` → `CableNetwork`, `CableChunks`, `CableViews`

**Files:**
- Create: `world/cable/CableChunks.java`, `world/cable/CableViews.java`
- Modify: `world/cable/CableNetwork.java`, appelants de `views` et `loadedSpeakers` (`grep -rn "\.views(\|loadedSpeakers(" src`)

**Interfaces:**
- `CableChunks` (package-private, final) : construit avec le `CableGraph` ; `List<DevicePos> devicesIn(ChunkPos)`, `void invalidate()` (remplace `byChunk = null`). `CableNetwork` le tient dans un champ ; `touched` appelle `invalidate()`. `chunkLoaded`/`chunkUnloaded` restent dans `CableNetwork` (ils ont besoin de `changes`, `isDirty` et du niveau) et appellent `devicesIn`.
- `CableViews` (public, final, sans état) : `static List<CableView> at(CableGraph graph, BlockPos pos)`, avec `view(LooseCable)`, `view(SocketRef, Segment)`, `spot(SocketRef)` privés. `CableNetwork.views(pos)` devient une façade d'une ligne, ou ses appelants passent à `CableViews.at(network.graph(), pos)` (choisir ce qui garde le moins d'appelants à réécrire ; noter le choix).
- `loadedSpeakers` reste dans `CableNetwork` (il lit le niveau).

- [ ] **Step 1:** créer `CableChunks` et `CableViews`, déplacer le code ; compiler (`./gradlew compileJava compileClientJava compileGametestJava -q`) → 0 erreur.
- [ ] **Step 2:** `./gradlew build` → vert.
- [ ] **Step 3:** `./gradlew codeQuality --continue`. Si `CableNetwork` dépasse encore un seuil, sortir aussi la vie des appareils (`removed`, `canMove`, `move`, `powered`, `blockChanged`, `clipLost`) dans `CableDevices`, construit avec le réseau, et le noter comme ruling.
- [ ] **Step 4:** commit `Split the chunk index and the cable views out of the cable network`.

### Task 3: La clé d'un refus va dans `core`, puis `CableGesture` se coupe

**Files:**
- Modify: `src/main/java/com/ravecraft/mod/core/cable/ConnectResult.java`
- Test: `src/test/java/com/ravecraft/mod/core/cable/ConnectResultTest.java` (créer ou compléter)
- Create: `world/cable/CableRefusals.java`, `world/cable/SocketAim.java`, `world/cable/CableClipGesture.java`
- Modify: `world/cable/CableGesture.java`, `world/cable/LooseCableGesture.java`, et les appelants de `CableGesture.clip` et `CableGesture.refuse`

**Interfaces:**
- `ConnectResult.refusalKey()` : `String`, mêmes valeurs que `CableGesture.key` aujourd'hui (`TOO_FAR` → `"too_far"`, `ALREADY_LINKED` → `"already_linked"`, `TWO_PLAYERS` → `"two_players"`, `TOO_MANY` → `"too_many"`, `TOO_MANY_CLIPS` → `"too_many_clips"`, toute autre valeur → `"no_free_socket"`).
- `CableRefusals` (package-private, final, sans état) : `static InteractionResult refuse(Player, ConnectResult)`, `static InteractionResult refuse(Player, String key)`.
- `SocketAim` (package-private, final, sans état) : `static Optional<Device> device(BlockGetter, BlockPos)`, `static OptionalInt aimed(Device, BlockPos, Vec3)`, `static OptionalInt free(CableGraph, Device, BlockPos, Vec3)`, `static boolean taken(CableGraph, SocketRef)`, `static int stillFree(CableGraph, PendingCables.Start)`.
- `CableClipGesture` (public, final, sans état) : `public static InteractionResult clip(ServerPlayer, ItemStack, BlockPos, Direction, Vec3)`, avec `onCable`, `refusal`, `place`, `holds`, `keepHeld` (ce dernier package-private).
- `CableGesture` garde `use`, `click`, `leftToOffHand`, `unplugs`, `unplug`, `letGo`, `give`.

- [ ] **Step 1: test rouge**

```java
@ParameterizedTest
@CsvSource({"TOO_FAR,too_far", "ALREADY_LINKED,already_linked", "TWO_PLAYERS,two_players", "TOO_MANY,too_many",
		"TOO_MANY_CLIPS,too_many_clips", "NO_FREE_SOCKET,no_free_socket"})
void refusalKeyNamesTheMessage(ConnectResult result, String key) { assertEquals(key, result.refusalKey()); }
```
(Compléter la liste avec chaque autre valeur de l'enum, attendue `no_free_socket`, sauf `CONNECTED`.)
- [ ] **Step 2:** `./gradlew test --tests '*ConnectResultTest'` → échec de compilation.
- [ ] **Step 3:** ajouter `refusalKey()` (un `switch` exhaustif) ; `CableGesture.key` disparaît.
- [ ] **Step 4:** `./gradlew test --tests '*ConnectResultTest'` → vert.
- [ ] **Step 5:** créer `CableRefusals`, `SocketAim`, `CableClipGesture` et y déplacer le code ; `LooseCableGesture.looseEndNear`/`isEnd`/`colorOf` restent sauf si son couplage dépasse encore 20, auquel cas ils rejoignent `SocketAim` (ruling) ; compiler → 0 erreur.
- [ ] **Step 6:** `./gradlew build` → vert ; `codeQuality` → plus de violation sur `CableGesture`, `LooseCableGesture` et les nouvelles classes.
- [ ] **Step 7:** commit `Split the cable gestures by gesture`.

### Task 4: `PendingCables` → `PendingCables`, `CableStock`

**Files:**
- Create: `world/cable/CableStock.java`
- Modify: `world/cable/PendingCables.java`, appelants de `PendingCables.last` (`grep -rn "PendingCables\.\(last\|take\|refund\|holds\)" src`)

**Interfaces:**
- `CableStock` (package-private, final, sans état) : le câble que porte un joueur. `static boolean take(ServerPlayer, int color)`, `static void refund(ServerPlayer, int color, int count)`, `static boolean holds(ServerPlayer, int color)`.
- `PendingCables` garde l'état par joueur et ses gestes ; `reaches`, `gone`, `last` y restent, sauf si `GodClass` persiste : alors ils vont dans `CableReach` (package-private, sans état), en ruling.
- Si `refund` contient un calcul (combien rendre), ce calcul va dans `core.cable` avec son test, écrit avant (rouge puis vert). Sinon rien dans `core`.

- [ ] **Step 1:** lire `refund`, `take`, `holds`, `prune` ; décider s'il y a un calcul à sortir et noter la décision.
- [ ] **Step 2:** créer `CableStock`, déplacer le code ; compiler → 0 erreur.
- [ ] **Step 3:** `./gradlew build` → vert ; `codeQuality` → plus de violation sur `PendingCables` et `CableStock`.
- [ ] **Step 4:** commit `Split the carried cable stock from the pending cables`.

### Task 5: Bilan 6b

- [ ] **Step 1:** `./gradlew build` et `./gradlew codeQuality --continue` ; décompte des violations.
- [ ] **Step 2:** ligne « 6b » au tableau « Avancement » de la spec des règles, nouveau décompte ; rulings dans la section « Décisions » de la spec du chantier 6.
- [ ] **Step 3:** commit `Record the progress of the cable split`.
