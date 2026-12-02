# Chantier 6a : découper les classes audio — plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** `SpeakerPlayback` et `SpeakerHosts` passent sous les seuils de `codeQuality` sans changer le comportement.

**Architecture:** chaque classe se coupe par responsabilité ; les nouvelles parties sont des champs d'`AudioParts`, créées au constructeur. Les méthodes publiques appelées par les GameTests restent où elles sont.

**Tech Stack:** Java 25, Fabric 26.3 (noms Mojang), JUnit 5, GameTests Fabric.

**Spec:** [docs/superpowers/specs/2026-12-02-game-classes-split-design.md](../specs/2026-12-02-game-classes-split-design.md), section 6a.

## Global Constraints

- Aucun changement de comportement : les 369 GameTests et les tests JUnit restent verts, leurs assertions inchangées.
- Seuils : `CouplingBetweenObjects` ≤ 20, `ClassFanOutComplexity` ≤ 20, 400 lignes, 25 méthodes, pas de `GodClass`.
- Javadoc sur chaque classe, méthode publique ou protégée, et méthode de plus de 10 lignes ; `@param`/`@return` sur les publiques.
- Pas d'état `static` modifiable ; l'état vit dans les instances d'`AudioParts`.
- Code, commentaires et commits en anglais, sans attribution. Fichiers en CRLF (`python "$TEMP/crlf.py"`).
- Vérification : `./gradlew build` vert et `./gradlew codeQuality --continue` sans violation dans les classes touchées.

## Review Focus

1. Une enceinte qui joue garde sa position quand on la met en pause, la reprend, la lâche, la ramasse ou la range (positions vivantes : `liveQueue`).
2. Le délai de démarrage grandit avec la position de reprise (1 tick par 2,5 s) : un morceau repris loin n'est pas jeté comme illisible.
3. PREVIOUS redémarre le morceau après 3 s, sinon remonte l'historique jusqu'à une entrée dont le propriétaire est en ligne.
4. Une enceinte lâchée puis ramassée (ou par un entonnoir) reprend ; une enceinte qui despawn s'arrête ; un doublon d'id reçoit un id neuf.
5. Un joueur qui se déconnecte avec une enceinte en main la met en pause et elle ne reprend pas seule à son retour.

Ces cas sont couverts par les GameTests existants (`SharedQueueGameTest`, `SpeakerPlayerGameTest`, `CarriedSpeakerGameTest`, `CarriedSpeakerIdentityGameTest`, `PartySpeakerGameTest`) ; le point 2 reçoit en plus un test JUnit (tâche 1).

---

### Task 1: Le délai de démarrage sort dans `core`

**Files:**
- Create: `src/main/java/com/ravecraft/mod/core/queue/StartTimeout.java`
- Create: `src/test/java/com/ravecraft/mod/core/queue/StartTimeoutTest.java`
- Modify: `src/main/java/com/ravecraft/mod/world/audio/SpeakerPlayback.java` (constantes `START_TIMEOUT_TICKS`, `SKIPPED_MS_PER_TICK`, `tick()`)

**Interfaces:**
- Produces: `public final class StartTimeout` avec `public static final int BASE_TICKS = 200;` et `public static long ticks(long startPositionMs)`.

- [ ] **Step 1: Test rouge**

```java
@Test void fromTheStartWaitsTheBase() { assertEquals(200, StartTimeout.ticks(0)); }
@Test void growsOneTickPerTwoAndAHalfSeconds() { assertEquals(201, StartTimeout.ticks(2_500)); assertEquals(224, StartTimeout.ticks(60_000)); }
@Test void partialStepsDoNotCount() { assertEquals(200, StartTimeout.ticks(2_499)); }
```

- [ ] **Step 2:** `./gradlew test --tests '*StartTimeoutTest'` → échec de compilation (classe absente).
- [ ] **Step 3:** écrire `StartTimeout` (Javadoc reprise de `SpeakerPlayback`) ; `SpeakerPlayback.tick()` appelle `StartTimeout.ticks(playing.clock.startPositionMs())` ; `START_TIMEOUT_TICKS` et `SKIPPED_MS_PER_TICK` disparaissent de `SpeakerPlayback` (aucun autre appelant).
- [ ] **Step 4:** `./gradlew test --tests '*StartTimeoutTest'` → vert.
- [ ] **Step 5:** commit `Move the stream start timeout into core`.

### Task 2: `SpeakerPlayback` → `PlayingSpeakers`, `SpeakerTransport`, `SpeakerPlayback`

Ruling à consigner : la spec nommait `LiveQueues` la partie « file vivante ». En lisant le code, l'état partagé est la map `playingBySpeaker` ; la lecture et l'écriture d'une file sont des lignes simples sur `SpeakerHandle`. La partie devient donc `PlayingSpeakers` (ce qui joue et à quelle position), et `queueOf`/`update` deviennent des méthodes par défaut de `SpeakerHandle`.

**Files:**
- Create: `world/audio/PlayingSpeakers.java`, `world/audio/SpeakerTransport.java`
- Modify: `world/audio/SpeakerPlayback.java`, `world/audio/SpeakerHandle.java`, `world/audio/AudioParts.java`, `world/audio/SpeakerCommands.java`
- Test: GameTests existants (aucun changement d'assertion)

**Interfaces:**
- `SpeakerHandle` : `default SpeakerQueue queue()` (= `data().queue()`) et `default void setQueue(SpeakerQueue queue)` (= `setData(data().withQueue(queue))`). Remplacent `SpeakerPlayback.queueOf` et `update`.
- `PlayingSpeakers` (package-private, final) : la classe `Playing` (déplacée), la map `playingBySpeaker`, et :
  `boolean isPlaying(UUID)`, `Optional<UUID> keyOf(int sessionId)`, `Optional<UUID> entryOf(UUID speaker)`, `void put(UUID speaker, int sessionId, UUID entryId, PlaybackClock clock, int startTick)`, `boolean remove(UUID speaker)`, `void heard(int sessionId)`, `List<UUID> silent(int nowTick)` (utilise `StartTimeout`), `Optional<Integer> sessionOf(UUID speaker)`, `Set<UUID> speakers()` (copie), `SpeakerQueue liveQueue(UUID speaker, SpeakerQueue stored)`.
- `SpeakerTransport` (public final, constructeur package-private `SpeakerTransport(AudioParts parts)`, `static SpeakerTransport of(MinecraftServer)`) : `RNG`, `PREVIOUS_RESTART_MS`, `historyBySpeaker`, et `start`, `play`, `clear`, `pause`, `stop`, `advance`, `previous`, `removeEntry`, `dropUnreadable`, `forget(UUID speaker)` (retire l'historique), `onlinePlayers`.
- `SpeakerPlayback` garde : `of`, `onStreamStarted`, `onStreamClose`, `onStreamResult`, `onChunk`, `tick`, `onJoin`, `onDisconnect`, `pauseAt`, `pauseRemoved`, `stopAt`, `detach`, `resume`, `pauseAll`, `isPlaying`, `liveQueue(UUID, SpeakerQueue)` — tous délèguent à `PlayingSpeakers` et `SpeakerTransport`.
- `AudioParts` : champs `playing()` et `transport()`, créés avant `playback`.
- `SpeakerCommands` : `playback(speaker).play/stop/pause/advance/previous/removeEntry/clear` → `transport(speaker).…` ; `queueOf(speaker)` → `speaker.queue()` ; `update(speaker, q)` → `speaker.setQueue(q)` ; `markDirty(speaker)` → `AudioParts.of(server).watchers().markDirty(speaker.id())` ; `SpeakerPlayback.RNG` → `SpeakerTransport.RNG`.

- [ ] **Step 1:** ajouter `queue()`/`setQueue()` à `SpeakerHandle`, remplacer `queueOf`/`update` partout (main et gametest) ; compiler (`./gradlew compileJava compileGametestJava -q`) → 0 erreur.
- [ ] **Step 2:** créer `PlayingSpeakers`, y déplacer `Playing` et la map ; `SpeakerPlayback` l'utilise via `parts.playing()` ; compiler → 0 erreur.
- [ ] **Step 3:** créer `SpeakerTransport`, y déplacer les commandes et l'historique ; réécrire `SpeakerCommands` et les appels de `SpeakerPlayback` ; compiler → 0 erreur.
- [ ] **Step 4:** `./gradlew build` → vert, 369 GameTests.
- [ ] **Step 5:** `./gradlew codeQuality --continue` → plus de violation sur `SpeakerPlayback`, `PlayingSpeakers`, `SpeakerTransport`, `SpeakerCommands`.
- [ ] **Step 6:** commit `Split the speaker playback into what plays and the transport commands`.

### Task 3: `SpeakerHosts` → `SpeakerHosts`, `DroppedSpeakers`, `ParkedSpeakers`

Ruling à consigner : la spec regroupait portées et lâchées dans `CarriedSpeakers`. Le report d'un porteur (`carried`) vit au cœur du suivi des hôtes, comme `placed` ; ce qui se détache proprement, ce sont les objets au sol (avec leurs pertes et leurs nouvelles tentatives) et les sessions mises en attente. D'où deux classes à la place d'une.

**Files:**
- Create: `world/audio/DroppedSpeakers.java`, `world/audio/ParkedSpeakers.java`
- Modify: `world/audio/SpeakerHosts.java`, `world/audio/AudioParts.java`, appelants de `dropped`, `droppedRemoved`, `parkedQueue`

**Interfaces:**
- `SpeakerHosts` garde : `hostTracker`, `idsByBlock`, `lastQueues`, `carriedTicks`, `of`, `init` (les événements d'entité appellent `parts.drops()`), `handle`, `placed`, `removed`, `carried`, `destroyed`, `disconnected`, `stored`, `tick`, `isTracked`, `blockHost`, `forgetId`, et, en package-private pour ses deux parties : `HostTracker<SpeakerHost> tracker()`, `void arrived(SpeakerHandle, HostTracker.Verdict)`, `@Nullable SpeakerQueue takeLastQueue(UUID)`.
- `DroppedSpeakers` (public final, `of(server)`) : `idsByDrop`, `dropLosses`, `pendingDrops`, l'enum `DropLoss` ; `public void dropped(ItemEntity)`, `public void droppedRemoved(ItemEntity)`, `void retry()`, `@Nullable DropLoss takeLoss(UUID)`, `void forget(UUID)`.
- `ParkedSpeakers` (public final, `of(server)`) : le record `Parked`, la map ; `void park(UUID, @Nullable SpeakerQueue last, boolean resume, @Nullable UUID carrier)`, `void settleDrop(UUID, @Nullable SpeakerQueue, @Nullable DropLoss)`, `Optional<Parked> take(UUID)`, `void remove(UUID)`, `void carrierLeft(UUID player)` (le `replaceAll` de `disconnected`), `public Optional<SpeakerQueue> parkedQueue(UUID)`.
- `SpeakerHosts.parkedQueue` est retiré ; ses appelants (GameTests) passent à `ParkedSpeakers.of(server).parkedQueue(id)`.

- [ ] **Step 1:** lister les appelants : `grep -rn "parkedQueue\|droppedRemoved\|\.dropped(" src`.
- [ ] **Step 2:** créer `DroppedSpeakers` et y déplacer le code des objets au sol ; compiler → 0 erreur.
- [ ] **Step 3:** créer `ParkedSpeakers` et y déplacer `Parked`, `park`, `settleDrop` et la part « attente » d'`arrived` et de `disconnected` ; réécrire les appelants ; compiler → 0 erreur.
- [ ] **Step 4:** `./gradlew build` → vert, 369 GameTests.
- [ ] **Step 5:** `./gradlew codeQuality --continue` → plus de violation sur les trois classes. Si `SpeakerHosts` dépasse encore le couplage, sortir aussi `carried` dans `CarriedSpeakers` (ruling).
- [ ] **Step 6:** commit `Split the speaker hosts into drops and parked sessions`.

### Task 4: Bilan 6a

- [ ] **Step 1:** `./gradlew build` et `./gradlew codeQuality --continue` ; décompte des violations (`count_violations.py`).
- [ ] **Step 2:** dans la spec des règles, ligne « 6a » au tableau « Avancement » et nouveau décompte ; consigner les rulings dans la section « Décisions » de la spec du chantier 6.
- [ ] **Step 3:** commit `Record the progress of the audio split`.
