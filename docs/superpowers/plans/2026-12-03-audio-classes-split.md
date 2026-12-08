# Chantier 7b : les classes audio du client — plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** `RenderSession`, `AudioWorker`, `OcclusionScheduler` et `ReverbScheduler` passent sous les seuils de taille ; leurs décisions (numérotation des sorties, rampes d'occlusion, gain d'une sortie, flux remplacés, échéances des sondes, mémoire d'espace, publication de la réverbération) sortent dans `core` avec leurs tests JUnit.

**Architecture:** chaque grosse classe garde l'orchestration et son contrat (tick qui ne lève jamais, fil audio, publication `volatile`) ; ce qui parle au monde ou à OpenAL sort dans une classe client du même paquet `client.audio.render`, ce qui se calcule sort dans `core`. Pas de nouveau paquet : `core.audio.stream` (à côté de `GroupMatcher`), `core.acoustics.occlusion` (à côté de `LossSmoother` et `OcclusionGate`), `core.acoustics.reverb` (à côté de `SpaceSlots`).

**Tech Stack:** Java 25, Fabric 26.3 (noms Mojang), OpenAL (LWJGL), JUnit 5.

**Spec:** [docs/superpowers/specs/2026-12-03-client-state-design.md](../specs/2026-12-03-client-state-design.md), « Sous-chantiers » (7b) et « Règles communes ».

## Global Constraints

- Aucun changement de comportement ni de son : mêmes gains, mêmes rampes, mêmes échéances, même ordre des opérations dans un pas audio et dans un tick. Tests existants verts, assertions inchangées.
- `core` n'importe ni Minecraft ni le reste du mod ; ses paquets ne forment aucun cycle. Dépendances autorisées : `occlusion` → `radiation` (nouvelle, sans cycle : `radiation` n'importe pas `occlusion`), `reverb` → `occlusion` (existante). Rien de nouveau dans la racine `core.acoustics`.
- Chaque nouvelle classe de `core` a son test JUnit, écrit et vu rouge avant l'implémentation.
- Seuils dans les classes touchées ou créées : couplage ≤ 20, fan-out ≤ 20, 400 lignes, 25 méthodes, 6 paramètres, pas de `GodClass`, complexité cognitive ≤ 15.
- Les valeurs lues par le fil audio restent `volatile` ou passent par les structures concurrentes existantes ; ce qui n'est touché que par un fil le reste.
- Javadoc, CRLF, commits en anglais sans attribution.
- Vérification de chaque tâche : `./gradlew build` vert, puis `./gradlew codeQuality --continue` sans violation dans les classes de la tâche.

## Review Focus

1. Une nouvelle sortie prend sa première occlusion d'un coup (pas de fondu depuis « non étouffé »), une sortie qui perd son occlusion repart à zéro, une sortie hors de portée n'a pas de source.
2. Un groupe d'enceintes remplacé fait un fondu croisé : les sorties qui partent finissent leur fondu (jamais coupées par un nouveau numéro), un groupe en place garde son numéro.
3. Sans source OpenAL disponible : un seul avertissement, nouvel essai après 5 s, les sorties choisies prennent les sources dès qu'il y en a.
4. Le calque « salles » de la vue du son mesure tout de suite à l'activation ; entrer ou sortir d'un fluide mesure l'espace d'écoute tout de suite ; un tag rechargé (F3+T) remesure les matériaux.
5. Un tick d'occlusion ou de réverbération qui échoue ne fait pas planter le client et garde les dernières valeurs publiées.

Couverture : les tests JUnit des nouvelles classes de `core` (points 1, 2, 4 pour les échéances) ; points 3 à 5 en jeu (`runClient`, tâche 5).

---

### Task 1: `RenderSession` — numérotation dans `core`, groupe et hôte au client

**Files:**
- Create: `src/main/java/com/ravecraft/mod/core/audio/stream/OutputRenumbering.java`, `src/test/java/com/ravecraft/mod/core/audio/stream/OutputRenumberingTest.java`, `src/client/java/com/ravecraft/mod/client/audio/render/LinkedGroup.java`, `src/client/java/com/ravecraft/mod/client/audio/render/HostPointing.java`
- Modify: `src/client/java/com/ravecraft/mod/client/audio/render/RenderSession.java`

**Interfaces:**
- Produces:
  - `record OutputRenumbering.Plan(List<GroupMatcher.Numbered> groups, Set<Integer> fadeOut, Set<Integer> drop)` et `static Plan OutputRenumbering.plan(List<Numbered> before, List<SpeakerGroups.Group> now, Set<Integer> present, Set<Integer> fading)`. Règles reprises de `renumber` : premiers numéros neufs = `max(present) + 1` (0 si vide) ; `fadeOut` = `result.left()` ; `drop` = `present` moins les numéros de `groups`, moins `fading`, moins `fadeOut`.
  - `LinkedGroup` (client, ex-`Heard`, package-private, mêmes méthodes : `numbered()`, `centre()`, `blocks()`, `shape()`, `anchorFacing()`, `read(ClientLevel)`).
  - `HostPointing` (client, package-private, statique sans état) : `static @Nullable SpeakerAxis axisOf(SpeakerHostPayload, ClientLevel)`, `static double volumeOf(SpeakerHostPayload)`.

- [ ] **Step 1:** écrire `OutputRenumberingTest` : `freshNumbersStartAboveFadingOutputs` (présents {0, 1}, 1 en fondu, un nouveau groupe → numéro 2) ; `leftGroupsFadeOut` (un groupe disparu → son numéro dans `fadeOut`, pas dans `drop`) ; `outputsWithoutGroupAreDropped` (numéro présent, ni groupe, ni fondu, ni parti → `drop`) ; `fadingOutputsAreKept` ; `groupInPlaceKeepsItsNumber` ; `emptyPresentStartsAtZero`.
- [ ] **Step 2:** `./gradlew test --tests '*OutputRenumberingTest'` → échec de compilation (classe absente).
- [ ] **Step 3:** implémenter `OutputRenumbering`, puis `./gradlew test --tests '*OutputRenumberingTest'` → vert.
- [ ] **Step 4:** `RenderSession.renumber` appelle `OutputRenumbering.plan(...)` puis applique le plan (garder ou créer la sortie de chaque groupe, marquer `leaving` les `fadeOut`, retirer les `drop`) ; `Heard` sort dans `LinkedGroup`, `axisOf` et `volumeOf` dans `HostPointing`.
- [ ] **Step 5:** `./gradlew build` vert ; `codeQuality` : plus de violation sur `RenderSession`, aucune sur les nouvelles classes.
- [ ] **Step 6:** commit `Split the render session's numbering and linked groups`.

### Task 2: `AudioWorker` — rampes et gain dans `core`, sources au client

**Files:**
- Create: `core/acoustics/occlusion/OcclusionRamp.java`, `core/acoustics/occlusion/HeadRamp.java`, `core/acoustics/occlusion/OutputGain.java` et leurs tests dans `src/test/java/com/ravecraft/mod/core/acoustics/occlusion/`, `client/audio/render/SourcePool.java`
- Modify: `client/audio/render/AudioWorker.java`, `client/audio/render/RenderOutput.java`

**Interfaces:**
- Produces:
  - `OcclusionRamp(double rampMs)` : `boolean step(boolean known, double lossDb, double highLossDb, double dtMs)` (inconnue : remet les deux `LossSmoother` à zéro, pertes 0, rend `false` ; connue : fait avancer les deux rampes, rend `true`), `double lossDb()`, `double highLossDb()`. Remplace `RenderOutput.lossRamp` et `highRamp` (champ `occlusionRamp`) ; `lossDb` et `highLossDb` de `RenderOutput` restent, recopiés par le worker.
  - `HeadRamp(double rampMs)` : `void step(ListenerPerception target, double dtMs)`, `double lossDb()`, `double highLossDb()`, `double blur()`.
  - `OutputGain.heard(BandGains bands, boolean filter, boolean powered, boolean known, double lossDb)` : gain de bande (`loudest()` avec filtre, `mid()` sans), 0 si non alimentée, puis `OcclusionGate.gain(gain, known, lossDb)`.
  - `SourcePool(AcousticRenderer renderer)` (client) : tient `free`, `held`, la `RetryCooldown` de 5 s et l'avertissement unique ; `void dropDead(long now)`, `void assign(List<RenderOutput> outputs, Map<OutputKey, Double> gains, int max, boolean efx, long now)`, `void releaseAll()`. Le pacer d'une session sans source est recalé comme aujourd'hui (`giveBack`).

- [ ] **Step 1:** écrire `OcclusionRampTest` (`unknownResetsToZero`, `firstKnownValueIsTakenAtOnce`, `laterValuesRamp`, `unknownAgainRestartsFromNextValue`), `HeadRampTest` (`startsAtFirstPerception`, `movesTowardNewPerception`), `OutputGainTest` (`unpoweredIsSilent`, `filterUsesLoudestBand`, `noFilterUsesMids`, `unknownOcclusionRanksZero`, `lossIsAppliedInDecibels`), avec les valeurs de `LossSmoother` et `OcclusionGate`.
- [ ] **Step 2:** `./gradlew test --tests '*OcclusionRampTest' --tests '*HeadRampTest' --tests '*OutputGainTest'` → échec de compilation.
- [ ] **Step 3:** implémenter les trois classes ; les trois tests → verts.
- [ ] **Step 4:** `AudioWorker.weigh` passe par `OutputGain` et `RenderOutput.occlusionRamp`, `stepHead` par `HeadRamp` ; la gestion des sources (`dropDeadOutputs`, `assignSources`, `acquire…`, `release`, `giveBack`, `releaseAll`) sort dans `SourcePool`. Le worker garde le fil, EFX, la pause, le pas et le mixage.
- [ ] **Step 5:** `./gradlew build` vert ; `codeQuality` : plus de violation sur `AudioWorker`, aucune sur les nouvelles classes ni sur `RenderOutput`.
- [ ] **Step 6:** commit `Split the audio worker's ramps, gain and sources`.

### Task 3: `OcclusionScheduler` — flux remplacés dans `core`, monde et traces au client

**Files:**
- Create: `core/acoustics/occlusion/AudibleRoster.java` et son test, `client/audio/render/OcclusionWorld.java`, `client/audio/render/OcclusionTraceOps.java`
- Modify: `client/audio/render/OcclusionScheduler.java`

**Interfaces:**
- Produces:
  - `AudibleRoster<K, S>` : `Set<K> update(List<S> loudestFirst, Function<S, K> key)` rend les clés vivantes de ce tick, sans celle d'un flux qui en remplace un autre sous la même clé (comparé par identité), une seule fois ; `@Nullable S get(K)` ; `void clear()`.
  - `OcclusionWorld` (client) : tient les `BlockAcoustics`, `MediumResolver`, la grille et le traceur, construits depuis la même `OcclusionSettings` ; `void refresh(OcclusionSettings)`, `OcclusionTracer tracerFor(ClientLevel, OcclusionSettings)`, `@Nullable WorldAcousticGrid grid()`, `void leave()`, `void onTagsReloaded()` (drapeau `volatile`). `OcclusionScheduler.grid()` et `onTagsReloaded()` délèguent.
  - `OcclusionTraceOps` (client, ex-classe interne `TraceOps`) : reçoit le traceur, les réglages, l'oreille, la capture, la rota, l'ensemble des échecs et `SoundViewSnapshots` ; garde `direct(...)` et la publication « pertes d'abord, drapeau ensuite ».

- [ ] **Step 1:** écrire `AudibleRosterTest` : `newKeysAreAlive`, `sameStreamStaysAlive`, `replacedStreamIsLeftOutOnce`, `replacedStreamIsAliveTheTickAfter`, `getFindsThisTicksStream`, `clearForgetsEverything`.
- [ ] **Step 2:** `./gradlew test --tests '*AudibleRosterTest'` → échec de compilation.
- [ ] **Step 3:** implémenter `AudibleRoster` ; test → vert.
- [ ] **Step 4:** `sortAudible` utilise `AudibleRoster` ; `refreshAcoustics`, `tracerFor` et la partie « niveau » de `leaveLevel` sortent dans `OcclusionWorld` ; `TraceOps`, `direct` et `publish` dans `OcclusionTraceOps`. `isAudible` reste statique dans `OcclusionScheduler`.
- [ ] **Step 5:** `./gradlew build` vert ; `codeQuality` : plus de violation sur `OcclusionScheduler`, aucune sur les nouvelles classes.
- [ ] **Step 6:** commit `Split the occlusion scheduler's world and traces`.

### Task 4: `ReverbScheduler` — échéances, mémoire et publication dans `core`, espaces au client

**Files:**
- Create: `core/acoustics/reverb/ProbeSchedule.java`, `core/acoustics/reverb/SpaceMemory.java`, `core/acoustics/reverb/ReverbPublication.java` et leurs tests, `client/audio/render/ListenerSpace.java`, `client/audio/render/SpeakerSpaces.java`
- Modify: `client/audio/render/ReverbScheduler.java`

**Interfaces:**
- Produces:
  - `ProbeSchedule` (statique) : constantes `LISTENER_PERIOD = 40`, `LISTENER_MOVE = 1`, `SPEAKER_PERIOD = 100` (déplacées de `ReverbScheduler`) ; `static boolean listenerDue(boolean started, long tick, long startTick, double dx, double dy, double dz)`, `static boolean slotDue(boolean entered, boolean running, long tick, long startTick)`.
  - `SpaceMemory<K>` : `boolean same(K key, boolean known, double lossDb, double sameSpaceLossDb)` (hystérésis de `SpaceSlots.sameSpace` d'après le tick précédent), `void endTick()` (ce tick devient le précédent), `void clear()`.
  - `ReverbPublication` : `boolean changed(ReverbParams l, ReverbParams s1, ReverbParams s2, Echo echo, EchoSettings echoSettings)` rend `true` et retient les valeurs quand l'une d'elles change ; `EchoSettings echoSettings()` (dernières publiées, pour `silence()`). Départ : `SILENT`, `Echo.NONE`, `EchoSettings.DEFAULT`.
  - `ListenerSpace` (client) : sonde, fluide autour de la tête, forme, paramètres, écho ; `void reprobe(WorldAcousticGrid)`, `ReverbParams measure(Vec3 ear, Pass pass)` / `Echo echo()`, `void forceNext()` (calque salles, sortie de fluide), `void silence()`, `boolean running()`, `List<String> debugLines(boolean probed)`.
  - `SpeakerSpaces` (client) : les deux emplacements (sondes, échéances, origines, paramètres, sessions) et `SpaceMemory` ; `void reprobe(WorldAcousticGrid)`, `void assign(AcousticRenderer, AcousticSettings, Vec3 ear, Pass pass)`, `void run(Pass pass)`, `ReverbParams params(int slot)`, `void forceNext(long tick)`, `void silence()`, `int running()`.
  - `Pass` (record existant) devient un record package-private de premier niveau, avec le tick.

- [ ] **Step 1:** écrire `ProbeScheduleTest` (`neverStartedIsDue`, `periodElapsedIsDue`, `movedOneBlockIsDue`, `stillAndRecentIsNotDue`, `enteredSlotIsDue`, `runningSlotIsNotDueOnPeriod`, `idleSlotIsDueAfterPeriod`), `SpaceMemoryTest` (`firstTickUsesThreshold`, `hysteresisKeepsPreviousSide`, `endTickForgetsAbsentKeys`), `ReverbPublicationTest` (`sameValuesAreNotChanged`, `anyChangeIsChanged`, `changedRemembersValues`, `startsSilent`).
- [ ] **Step 2:** `./gradlew test --tests '*ProbeScheduleTest' --tests '*SpaceMemoryTest' --tests '*ReverbPublicationTest'` → échec de compilation.
- [ ] **Step 3:** implémenter les trois classes ; tests → verts.
- [ ] **Step 4:** `ReverbScheduler` garde `tick` (et son `try`), `measureTick`, `toggleRooms`, `active`, `reprobeIfChanged`, `silence`, `debugLines` et les compteurs du debug ; l'espace d'écoute sort dans `ListenerSpace`, les emplacements S1 et S2 dans `SpeakerSpaces`, les échéances dans `ProbeSchedule`, la publication dans `ReverbPublication`.
- [ ] **Step 5:** `./gradlew build` vert ; `codeQuality` : plus de violation sur `ReverbScheduler` (couplage, fan-out, longueur), aucune sur les nouvelles classes.
- [ ] **Step 6:** commit `Split the reverb scheduler's spaces, schedule and publication`.

### Task 5: Bilan 7b et vérification en jeu

- [ ] **Step 1:** `./gradlew build` vert ; `./gradlew codeQuality --continue` : 15 violations, toutes dans les classes de 7c (`SpeakerScreen`, `RowList`, `FoldersPopup`, `SoundViewRenderer`, `NetworkViewRenderer`, `CableRenderer`, `CableMesh`).
- [ ] **Step 2:** ligne « 7b » au tableau « Avancement » de la spec des règles, nouveau décompte ; décisions prises en route dans la section « Décisions » de la spec du chantier 7.
- [ ] **Step 3:** commit `Record the progress of the audio classes split`.
- [ ] **Step 4:** demander à l'utilisateur la vérification en jeu (`runClient`), points 3, 4 et 5 du Review Focus : musique derrière un mur puis à découvert, sous l'eau, dans une grande salle ; fondu d'un groupe d'enceintes reliées qu'on casse ; F3+T pendant la lecture.
