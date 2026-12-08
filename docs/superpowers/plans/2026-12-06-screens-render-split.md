# Chantier 7c : écrans et rendu — plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** `CableMesh`, `CableRenderer`, `SoundViewRenderer`, `NetworkViewRenderer`, `RowList`, `FoldersPopup` et `SpeakerScreen` passent sous les seuils ; la géométrie du câble, les tirets, l'entrée dans un bloc, les couleurs du testeur, l'état d'un glisser de ligne, le défilement d'une liste et les messages des dossiers sortent dans `core` avec leurs tests. `./gradlew codeQuality` est vert tout court à la fin.

**Architecture:** chaque grosse classe garde son contrat vanilla (overrides, appels à `super`, enregistrement des événements) et l'orchestration ; le dessin d'une partie (prises, chemins, salles, appareils, câbles, HUD, colonne de la bibliothèque) sort dans une classe client du même paquet ; ce qui se calcule sort dans `core`. Paquets `core` existants : `core.cable` (à côté de `CableCurve`, `ChainPlace`), `core.acoustics.debug.view` (à côté de `Crossing`, `Waypoint`), `core.ui` (à côté de `RowDrag`, `Scrollbar`), `core.library` (à côté de `LibraryFolders`).

**Tech Stack:** Java 25, Fabric 26.3 (noms Mojang), JOML (autorisé dans `core` : ArchUnit n'interdit que `net.minecraft..`, `net.fabricmc..`, `com.mojang..`), JUnit 5.

**Spec:** [docs/superpowers/specs/2026-12-03-client-state-design.md](../specs/2026-12-03-client-state-design.md), « Sous-chantiers » (7c) et « Règles communes » ; décompte dans [docs/superpowers/specs/2026-12-02-java-dev-rules-design.md](../specs/2026-12-02-java-dev-rules-design.md).

## Global Constraints

- Aucun changement de comportement ni de rendu : mêmes sommets, mêmes UV, mêmes couleurs, mêmes gizmos, même ordre de dessin, mêmes clics et sons. Les calculs déplacés dans `core` gardent leurs types (`Vector3f` en `float` pour le câble) pour sortir les mêmes valeurs au bit près.
- `core` n'importe ni Minecraft, ni Fabric, ni `com.mojang`, ni le reste du mod ; ses paquets ne forment aucun cycle. Aucune nouvelle dépendance entre paquets de `core`.
- Chaque nouvelle classe de `core` a son test JUnit, écrit et vu rouge avant l'implémentation.
- Seuils dans les classes touchées ou créées : couplage ≤ 20, fan-out ≤ 20, 400 lignes, 25 méthodes, 6 paramètres, pas de `GodClass`, complexité cognitive ≤ 15, cyclomatique ≤ 10. Pas de `@SuppressWarnings`.
- Pas d'état `static` mutable : les caches (`WeakHashMap` des câbles, traces du testeur) restent des champs d'instance.
- L'API `protected` de `RowList` utilisée par ses sous-classes (`PAD`, `HOVER`, `rowCount`, `row`, `drawEmpty`, `dropRange`, `onMove`, `cancelDrag`, `resetScroll`, `innerTop`, `rowRight`) ne change pas.
- Javadoc, CRLF, commits en anglais sans attribution.
- Vérification de chaque tâche : `./gradlew build` vert, puis `./gradlew codeQuality --continue` sans violation dans les classes de la tâche.

## Review Focus

1. Un câble vertical, un câble dont deux points se confondent et un câble qui fait un coude à angle aigu se dessinent comme avant (pas de NaN, onglet plafonné à 3).
2. Dans une liste qui se réordonne, un appui sans mouvement reste un clic (double-clic compris), un glisser lâché hors de la liste ou à sa place ne déplace rien, une ligne qui disparaît pendant le glisser l'annule.
3. Le popup des dossiers ignore le résultat d'une boîte de dialogue annulée, remplacée ou arrivée après sa fermeture.
4. Redimensionner l'écran de l'enceinte garde le filtre de recherche, la vue (arbre ou liste) et le popup ouvert ; `E` ne ferme pas l'écran pendant la saisie.
5. Le testeur de réseau atténue tout ce qui n'est pas sur le chemin de l'enceinte visée, et le HUD de la vue du son garde ses lignes.

Couverture : tests JUnit de `CableTube` (1), `RowPress` et `RowScroll` (2) ; points 3 à 5 en jeu (`runClient`, tâche 8).

---

### Task 1: `CableMesh` — le tube dans `core`, les prises au client

**Files:**
- Create: `src/main/java/com/ravecraft/mod/core/cable/CableTube.java`, `src/test/java/com/ravecraft/mod/core/cable/CableTubeTest.java`, `src/client/java/com/ravecraft/mod/client/render/CablePlug.java`
- Modify: `client/render/CableMesh.java`, `client/render/CableRenderer.java`, `client/render/PendingCableRenderer.java`

**Interfaces:**
- Produces:
  - `CableTube` (core, statique, JOML) : constantes `PIXEL = 1F / 16`, `SIDES = 4` ; `static Vector3f local(Vec point, Vec origin)` ; `static Vector3f[][] rings(List<Vec> points, Vec origin)` (les quatre coins de chaque section, relatifs à `origin`, onglet compris) ; `static float[] along(Vector3f[][] rings)` (distance le long du tube, en pixels) ; `static Vector3f[] between(Vector3f[] start, Vector3f[] end, float part)` ; `static Vector3f centre(Vector3f[] ring)`. Y passent, inchangés : `direction`, `mitred`, `across`, `side`, `square`, `ring` et les constantes `HALF_WIDTH`, `VERTICAL`, `LEANING`, `SAME_POINT`, `MAX_MITRE`, `CORNERS`.
  - `CablePlug` (client, `public final`, statique) : `submit(PoseStack, SubmitNodeCollector, Vec socket, Direction out, CableMesh.Paint paint, Vec origin)`, `static CableMesh.Paint paint(int light, int color)`, `static Vec tip(Vec socket, @Nullable Direction out)`, `static List<Vec> throughPlugs(Vec from, @Nullable Direction fromOut, List<Vec> curve, Vec to, @Nullable Direction toOut)` ; y passent `Box`, `boxFace`, `along(Vector3f, Direction, float)`, les régions `TIP_*`, `BODY_*`, `PLUG_HALF`, `PART_DEPTH`, `PLUG_LENGTH`.
  - `CableMesh` garde `TEXTURE`, `UNDYED`, `PIXEL` (= `CableTube.PIXEL`), `TEXEL`, `WHITE`, `lights`, `submit`, `renderType`, `vertex`, `local` (délègue à `CableTube.local`), `Paint`, `Span`, `piece`, `sideQuad`.

- [ ] **Step 1:** écrire `CableTubeTest` : `localIsRelativeToOrigin` ; `straightSectionIsOnePixelWide` (deux points sur x, coins à `PIXEL / 2` du centre sur chaque axe transverse) ; `alongCountsPixels` (points à 1 et 2 blocs → `{0, 16, 32}`) ; `rightAngleIsMitred` (trois points en L : la section du coude dépasse `PIXEL / 2` le long de la bissectrice, d'un facteur `√2`) ; `sharpBendMitreIsCapped` (aller-retour presque complet : étirement ≤ 3) ; `verticalCableHasFiniteSection` et `repeatedPointHasFiniteSection` (aucun NaN) ; `betweenInterpolatesCorners`.
- [ ] **Step 2:** `./gradlew test --tests '*CableTubeTest'` → échec de compilation (classe absente).
- [ ] **Step 3:** créer `CableTube` en déplaçant le code de `CableMesh` sans changer une opération ; test → vert.
- [ ] **Step 4:** `CableMesh.submit` appelle `CableTube.rings` et `CableTube.along`, `piece` appelle `CableTube.between` ; les prises sortent dans `CablePlug` ; `CableRenderer`, `PendingCableRenderer` (et `ClipMesh` s'il le faut) appellent `CablePlug`.
- [ ] **Step 5:** `./gradlew build` vert ; `codeQuality` : plus de violation sur `CableMesh` (`GodClass`, `FileLength`), aucune sur `CableTube` ni `CablePlug`.
- [ ] **Step 6:** commit `Split the cable mesh's tube and plugs`.

### Task 2: `CableRenderer` — forme et visibilité des câbles au client

**Files:**
- Create: `client/render/HangingCable.java`, `client/render/HangingCables.java`, `client/render/CableVisibility.java`
- Modify: `client/render/CableRenderer.java`

**Interfaces:**
- Consumes: `CablePlug.tip`, `CablePlug.throughPlugs` (tâche 1).
- Produces:
  - `HangingCable` (client, record package-private, ex-`Hanging`, mêmes composantes).
  - `HangingCables` (client, package-private) : le cache `WeakHashMap` et `Computed`, `GROUND_TICKS = 20` ; `HangingCables<T extends BlockEntity & CableDevice>` (même borne que `CableRenderer`) : `List<HangingCable> of(T device, Level level)` (ex-`hanging`, avec `compute`, `hang`) ; `@Nullable List<HangingCable> known(T device)`.
  - `CableVisibility` (client, statique) : `VIEW_DISTANCE = 64` ; `static boolean near(List<CableView> views, @Nullable List<HangingCable> known, Vec3 camera)` (ex-`anchorsNear`, `clipsNear`, `curvesNear`, `near`, même ordre d'essai).
  - `CableRenderer` garde `createRenderState`, `extractRenderState`, `back`, `submit`, `way`, `shouldRenderOffScreen`, `getViewDistance` (rend `CableVisibility.VIEW_DISTANCE`), `shouldRender`, `State` et `Drawn`.

- [ ] **Step 1:** déplacer `Hanging`, le cache et `compute`/`hang` dans `HangingCable` et `HangingCables`, les tests de distance dans `CableVisibility`. Pas de nouvelle classe `core` : la forme passe déjà par `ClippedCurve`, `LooseTail` et `CableSight`, testés ; les GameTests de câbles existants couvrent le comportement.
- [ ] **Step 2:** `./gradlew build` vert (GameTests de câbles compris) ; `codeQuality` : plus de violation sur `CableRenderer` (fan-out, couplage), aucune sur les nouvelles classes.
- [ ] **Step 3:** commit `Split the cable renderer's shaping and visibility`.

### Task 3: `SoundViewRenderer` — tirets et entrée dans `core`, chemins, salles et HUD au client

**Files:**
- Create: `src/main/java/com/ravecraft/mod/core/acoustics/debug/view/Dashes.java`, `.../view/BlockEntry.java` et leurs tests dans `src/test/java/com/ravecraft/mod/core/acoustics/debug/view/`, `client/debug/GizmoLines.java`, `client/debug/SoundPathGizmos.java`, `client/debug/SoundRoomGizmos.java`, `client/debug/SoundViewHud.java`
- Modify: `client/debug/SoundViewRenderer.java`

**Interfaces:**
- Produces:
  - `Dashes` (core) : `record Dash(Vec from, Vec to)` ; `static List<Dash> along(Vec a, Vec b, double period, int maxDashes)` : vide si la longueur est ≤ 0 ; période effective `max(period, length / maxDashes)` ; un tiret de demi-période tous les `période`, le dernier coupé à `b`.
  - `BlockEntry` (core) : `static Vec of(Vec source, Vec listener, int x, int y, int z)` : méthode des dalles du bloc `[x, x+1]×[y, y+1]×[z, z+1]`, axes de delta `< 1e-12` ignorés, paramètre borné à `[0, 1]` ; rend la source quand elle est dans le bloc.
  - `GizmoLines` (client, statique) : `line(Vec3, Vec3, int argb, float width, boolean onTop)`, `dashed(Vec3, Vec3, int argb, float width, boolean onTop, int maxDashes)` (via `Dashes.along` et `DASH_PERIOD = 0.8`), `text(...)`, `vec(Vec3)`, `vec3(Vec)`.
  - `SoundPathGizmos` : `MAX_PATHS = 8` ; `void draw(List<PathView>, Vec camera)` avec `path`, `direct` (via `BlockEntry.of`), `detours`, `waypoints`, `db`.
  - `SoundRoomGizmos` : `MAX_RAYS = 48`, `MAX_OPEN_RAY_DASHES = 6`, `SLOT_ALPHA` ; `void draw(...)` avec `slotRoom` et `rays`.
  - `SoundViewHud` : `void extract(GuiGraphicsExtractor)` avec `hudLines` et les formats `oneDecimal`, `twoDecimals`.
  - `SoundViewRenderer` garde `register`, `emit`, `camera`, `logFailure` et ses champs.

- [ ] **Step 1:** écrire `DashesTest` (`emptySegmentHasNoDash`, `shortSegmentUsesBasePeriod`, `longSegmentIsCappedAtMaxDashes`, `lastDashStopsAtEnd`) et `BlockEntryTest` (`entersFaceFacingSource`, `sourceInsideBlockIsEntry`, `axisAlignedSegmentIgnoresFlatAxes`, `blockBehindListenerClampsToListener`).
- [ ] **Step 2:** `./gradlew test --tests '*DashesTest' --tests '*BlockEntryTest'` → échec de compilation.
- [ ] **Step 3:** implémenter `Dashes` et `BlockEntry` ; tests → verts.
- [ ] **Step 4:** `entry` et le calcul de `dashed` passent par `core` ; le dessin se répartit dans `GizmoLines`, `SoundPathGizmos`, `SoundRoomGizmos`, `SoundViewHud`.
- [ ] **Step 5:** `./gradlew build` vert ; `codeQuality` : plus de violation sur `SoundViewRenderer`, aucune sur les nouvelles classes.
- [ ] **Step 6:** commit `Split the sound view renderer's paths, rooms and HUD`.

### Task 4: `NetworkViewRenderer` — palette dans `core`, appareils, câbles et HUD au client

**Files:**
- Create: `src/main/java/com/ravecraft/mod/core/cable/NetworkPalette.java`, `src/test/java/com/ravecraft/mod/core/cable/NetworkPaletteTest.java`, `client/render/NetworkDeviceGizmos.java`, `client/render/NetworkWireGizmos.java`, `client/render/NetworkViewHud.java`
- Modify: `client/render/NetworkViewRenderer.java`

**Interfaces:**
- Produces:
  - `NetworkPalette` (core) : les couleurs `BLUE`, `ORANGE`, `TEAL`, `IVORY`, `COPPER`, `RED`, `WHITE` et les largeurs et alphas actuels ; `static int outputColour(ChainPlace place)` (`NO_OUTPUT` → `TEAL`, sortie 2 → `ORANGE`, sinon `BLUE`) ; `static int withAlpha(int argb, int alpha)` ; `record Box(int stroke, float width, int fill)` et `static Box box(int colour, boolean lit, boolean aimed)` (visé > allumé > atténué, valeurs de `box`) ; `record Stroke(int alpha, float width)` et `static Stroke wire(boolean lit)`.
  - `NetworkDeviceGizmos` : `void draw(NetworkView, Vec3 camera, Vector3fc forward)` rend la `ChainPlace` focalisée (ou null) pour les câbles ; contient `aimed`, `devices`, `device`, `label`, `LABEL_HEIGHT`, `OUTLINE_PADDING`.
  - `NetworkWireGizmos` : traces en cache (champs d'instance, `GROUND_TICKS = 20`), `LineBudget` de `MAX_LINES = 4096` ; `void draw(NetworkView, ClientLevel, Vec3 camera, @Nullable ChainPlace focus)`, `void forget()` ; contient `traces`, `loadedGround`, `steps`, `clips`, `CLIP_HALF`.
  - `NetworkViewHud` : `void extract(GuiGraphicsExtractor)` avec `summary`.
  - `NetworkViewRenderer` garde `register`, `emit`, `logFailure` et `DRAW_DISTANCE` partagé (constante package-private).

- [ ] **Step 1:** écrire `NetworkPaletteTest` : `noOutputIsTeal`, `outputTwoIsOrange`, `otherOutputsAreBlue`, `withAlphaKeepsColour`, `aimedBoxIsStrongest`, `litBoxIsFilled`, `fadedBoxIsDim`, `litWireIsOpaqueAndWide`, `fadedWireIsDimAndThin`.
- [ ] **Step 2:** `./gradlew test --tests '*NetworkPaletteTest'` → échec de compilation.
- [ ] **Step 3:** implémenter `NetworkPalette` ; test → vert.
- [ ] **Step 4:** `box`, `outputColour`, `withAlpha` et le choix alpha/largeur des câbles passent par `NetworkPalette` (le `GizmoStyle` se construit depuis `NetworkPalette.Box`) ; le dessin se répartit dans `NetworkDeviceGizmos`, `NetworkWireGizmos`, `NetworkViewHud`.
- [ ] **Step 5:** `./gradlew build` vert ; `codeQuality` : plus de violation sur `NetworkViewRenderer`, aucune sur les nouvelles classes.
- [ ] **Step 6:** commit `Split the network view renderer's palette, devices, wires and HUD`.

### Task 5: `RowList` — appui, glisser et défilement dans `core`

**Files:**
- Create: `src/main/java/com/ravecraft/mod/core/ui/RowPress.java`, `src/main/java/com/ravecraft/mod/core/ui/RowScroll.java` et leurs tests dans `src/test/java/com/ravecraft/mod/core/ui/`
- Modify: `client/screen/widget/RowList.java`, `core/ui/RowDrag.java` et `RowDragTest`

**Interfaces:**
- Produces:
  - `RowDrag.moves(int from, int gap)` : `gap != from && gap != from + 1`.
  - `RowPress` (core, mutable) : `void press(int row, double y, boolean doubleClick)`, `void move(double y)` (via `RowDrag.started`), `void cancel()`, `boolean held()`, `boolean dragging()`, `int row()` (-1 sans appui) ; `Release release()` qui oublie l'appui et rend `sealed interface Release` : `None`, `Click(int row, boolean doubleClick)` (appui sans mouvement), `Drop(int row)` (après mouvement).
  - `RowScroll` (core, mutable) : `RowScroll(int rowH)` ; `int offset()`, `void reset()`, `void set(int offset)` ; `int max(int rows, int innerHeight)` ; `void clamp(int max)` ; `boolean wheel(double scrollY, int max)` (`false` si `max == 0`, sinon `offset - round(scrollY * rowH)` borné) ; `int rowAt(double yInside, int rows)` (-1 hors des lignes) ; `int autoStep(double mouseY, int innerTop, int innerHeight)` (`-rowH` dans la première ligne, `+rowH` dans la dernière, 0 ailleurs). La cadence de 100 ms reste dans `RowList` (horloge du jeu).
  - `RowList` garde son API `protected`, l'appui sur la barre, le dessin et le son ; ses champs `dragFrom`, `pressY`, `dragging`, `pressDoubleClick`, `scroll` deviennent un `RowPress` et un `RowScroll`.

- [ ] **Step 1:** écrire `RowPressTest` (`pressWithoutMoveIsClick`, `doubleClickIsKept`, `moveBeyondThresholdDrags`, `smallMoveStaysClick`, `releaseAfterDragIsDrop`, `releaseForgetsPress`, `cancelForgetsPress`, `releaseWithoutPressIsNone`), `RowScrollTest` (`maxIsZeroWhenRowsFit`, `wheelScrollsOneRowPerNotch`, `wheelIsClamped`, `wheelWithNothingToScrollIsRefused`, `rowAtCountsScroll`, `rowAtPastLastRowIsNone`, `autoStepNearTopGoesUp`, `autoStepNearBottomGoesDown`, `autoStepInMiddleIsZero`) et `RowDragTest.movesOnlyAwayFromOwnGaps`.
- [ ] **Step 2:** `./gradlew test --tests '*RowPressTest' --tests '*RowScrollTest' --tests '*RowDragTest'` → échec de compilation.
- [ ] **Step 3:** implémenter `RowDrag.moves`, `RowPress`, `RowScroll` ; tests → verts.
- [ ] **Step 4:** `RowList` délègue à `RowPress` et `RowScroll`.
- [ ] **Step 5:** `./gradlew build` vert ; `codeQuality` : plus de violation sur `RowList` (`TooManyMethods`, `GodClass`), aucune sur les nouvelles classes ni sur ses sous-classes.
- [ ] **Step 6:** commit `Move the row list's press and scroll to core`.

### Task 6: `FoldersPopup` — messages dans `core`, boîte de dialogue au client

**Files:**
- Create: `src/main/java/com/ravecraft/mod/core/library/FolderOutcome.java`, `src/test/java/com/ravecraft/mod/core/library/FolderOutcomeTest.java`, `client/screen/FolderDialog.java`
- Modify: `client/screen/FoldersPopup.java`

**Interfaces:**
- Produces:
  - `FolderOutcome` (core) : `record FolderOutcome(boolean save, String key, boolean warning)`, `key` vide quand il n'y a pas de message (pas d'`Optional` en champ, pas de `null` dans `core`), avec `static FolderOutcome ofAdd(LibraryFolders.Result)` et `static FolderOutcome ofExclude(LibraryFolders.Result)` : mêmes clés que les deux `switch` actuels (`added`, `replaced`, `duplicate`, `inside_existing`, `full` ; `excluded`, `excluded_replaced`, `already_excluded`, `inside_excluded`, `full`), `OUTSIDE_CHOSEN` → ni sauvegarde ni message. `full` garde son argument `LibraryFolders.MAX`, ajouté par le popup.
  - `FolderDialog` (client, package-private) : `FolderDialog(Library library, Listener listener)` avec `interface Listener { void chosen(Path folder); void cancelled(); void unavailable(); }` ; `void pick(String title)` (dossier de départ `user.home`, résultat ramené sur le fil client), `void abandon()` (le résultat en vol sera ignoré), `void close()`. Il tient le compteur de requêtes, le drapeau `closed` et l'avertissement de log.
  - `FoldersPopup` garde les modes, la disposition, les enfants, `add`/`exclude`/`remove` (via `FolderOutcome`), `save`, `setMode`, `setMessage` et le dessin.

- [ ] **Step 1:** écrire `FolderOutcomeTest` : un test par résultat et par action (`addedIsSaved`, `replacedIsSaved`, `duplicateWarns`, `insideExistingWarns`, `fullWarns`, `outsideChosenDoesNothing`, puis `excluded…` pour l'exclusion).
- [ ] **Step 2:** `./gradlew test --tests '*FolderOutcomeTest'` → échec de compilation.
- [ ] **Step 3:** implémenter `FolderOutcome` ; test → vert.
- [ ] **Step 4:** `add` et `exclude` passent par `FolderOutcome` ; `pickWithDialog`, `picked`, `cancelPick` et `pickRequest` sortent dans `FolderDialog`.
- [ ] **Step 5:** `./gradlew build` vert ; `codeQuality` : plus de violation sur `FoldersPopup`, aucune sur les nouvelles classes.
- [ ] **Step 6:** commit `Split the folders popup's outcomes and dialog`.

### Task 7: `SpeakerScreen` — tissu et colonne de la bibliothèque au client

**Files:**
- Create: `client/screen/SpeakerFabric.java`, `client/screen/LibraryColumn.java`
- Modify: `client/screen/SpeakerScreen.java`

**Interfaces:**
- Produces:
  - `SpeakerFabric` (client, record package-private) : `record SpeakerFabric(UUID speakerId, @Nullable BlockPos block, @Nullable Integer carried)` ; `static SpeakerFabric find(UUID speakerId)` (ex-`findBlock` puis, sans bloc, `findCarriedColour`, `BLOCK_SEARCH_RADIUS = 8`) ; `int colour()` (ex-`fabricColour` avec `placedSpeaker`).
  - `LibraryColumn` (client, package-private) : `LibraryColumn(ClientParts client, SessionParts session, UUID speakerId)` ; garde `flatView` (lu dans les préférences), `filter`, `search`, `library`, `viewButton`, `chooseButton` ; `void build(Rect area, int left, int top, int buttonsY, int buttonsHeight, WidgetSink sink, Runnable openFolders)` où `WidgetSink` est l'ajout de widget de l'écran (même forme que le `this::addRenderableWidget` passé à `ControlRow`) ; `void reload()`, `void tick()` (bouton « Choisir un dossier »), `boolean typing()` (`search.canConsumeInput()`), `void close()`. Le paramètre `Rect` plus la sink peuvent devenir un record si la limite de 6 paramètres l'exige.
  - `SpeakerScreen` garde `init` (bande, contrôles, file, boutons, surveillance), le popup (`openFolders`, `closeFolders`, routage des entrées), `reloadLibrary` (délègue), `libraryArea`, `removed`, `tick`, `isPauseScreen` et le dessin.

- [ ] **Step 1:** déplacer la recherche du tissu dans `SpeakerFabric` et la colonne de la bibliothèque (`initLibrary`, `toggleView`, `viewIcon`, `viewLabel`, filtre et vue) dans `LibraryColumn`. Pas de nouvelle classe `core` : la disposition est déjà dans `SpeakerLayout` (testée), le reste parle au monde ou aux widgets.
- [ ] **Step 2:** `./gradlew build` vert ; `codeQuality` : plus de violation sur `SpeakerScreen` (fan-out, couplage, longueur, `GodClass`), aucune sur les nouvelles classes.
- [ ] **Step 3:** commit `Split the speaker screen's fabric and library column`.

### Task 8: Bilan 7c, règles à jour et vérification en jeu

- [ ] **Step 1:** `./gradlew build` vert ; `./gradlew codeQuality` (sans `--continue`) vert : 0 violation.
- [ ] **Step 2:** ligne « 7c » au tableau « Avancement » de la spec des règles, décompte final à 0 ; décisions prises en route dans la section « Décisions » de la spec du chantier 7.
- [ ] **Step 3:** dans `CLAUDE.md`, retirer « Le code existant ne respecte pas encore toutes ces règles… » et la mention « sans violation dans le code touché (vert tout court une fois la mise en conformité terminée…) » : la règle devient « `./gradlew build` et `./gradlew codeQuality` verts ».
- [ ] **Step 4:** commit `Record the end of the Java rules remediation`.
- [ ] **Step 5:** demander à l'utilisateur la vérification en jeu (`runClient`) : câbles (vertical, coudé, branché, en main), testeur de réseau en visant une enceinte, vue du son (chemins et salles), écran de l'enceinte (glisser dans la file, défilement, recherche, vue, redimensionnement, popup des dossiers avec boîte de dialogue annulée).
