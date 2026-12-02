# Chantier 6c : découper les blocs, la machine, le registre et la configuration — plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** `MachineBlockEntity`, `MachineMenu`, les blocs `LinkedSpeakerBlock`, `SpeakerBlock`, `TripodBlock`, `MachineBlock`, `ModBlocks` et `AcousticSettingsJson` passent sous les seuils de `codeQuality` sans changer le comportement.

**Architecture:** les classes vanilla (block entity, menu, blocs) gardent leurs surcharges et leurs appels à `super` ; ce qui n'est pas leur contrat sort dans des classes à rôle unique. Le registre et le lecteur JSON se coupent par famille ou par section.

**Tech Stack:** Java 25, Fabric 26.3 (noms Mojang), JUnit 5, GameTests Fabric, datagen Fabric.

**Spec:** [docs/superpowers/specs/2026-12-02-game-classes-split-design.md](../specs/2026-12-02-game-classes-split-design.md), section 6c.

## Global Constraints

- Aucun changement de comportement : GameTests et tests JUnit verts, assertions inchangées.
- La sortie du datagen (`src/main/generated`) est identique avant et après (comparer avec `git diff --no-index` sur une copie).
- Le fichier de réglages acoustiques se lit et s'écrit à l'identique (`AcousticConfigTest`, `AcousticSettingsJsonTest` s'il existe).
- Seuils : `CouplingBetweenObjects` ≤ 20, `ClassFanOutComplexity` ≤ 20, 400 lignes, 25 méthodes, pas de `GodClass`.
- Javadoc, CRLF, commits en anglais sans attribution, pas d'état `static` modifiable.
- Vérification : `./gradlew build` vert et `./gradlew codeQuality --continue` sans violation dans les classes touchées.

## Review Focus

1. Un entonnoir remplit et vide la machine par les mêmes faces et dans les mêmes emplacements qu'avant (`WorldlyContainer`).
2. Le Maj+clic dans le menu de la machine envoie chaque objet au même emplacement qu'avant (entrées, moule, carburant, inventaire).
3. Une machine qui fabrique consomme la même énergie, produit le même résultat et s'arrête quand la sortie est pleine.
4. Ôter et remettre la grille d'une enceinte rend la même grille, avec sa couleur, et ne duplique rien en créatif.
5. Un fichier de réglages avec une section absente ou mal formée retombe sur les mêmes valeurs par défaut.

Couverture : les GameTests des machines et des enceintes (`Machine*GameTest`, `LinkedSpeaker*GameTest`, `PortableSpeaker*GameTest`, `TripodGameTest`…) et les tests JUnit de la configuration. Avant la tâche 1, vérifier qu'un GameTest couvre le point 1 et le point 2 (`grep -rn "quickMoveStack\|getSlotsForFace\|Hopper" src/gametest`) ; sinon, en écrire un d'abord, vert sur le code actuel.

---

### Task 1: `MachineBlockEntity` → `MachineBlockEntity`, `MachineInventory`, `MachineCrafting`

**Files:**
- Create: `blockentity/MachineInventory.java`, `blockentity/MachineCrafting.java`
- Modify: `blockentity/MachineBlockEntity.java`, appelants de `MachineBlockEntity.isEnergy` (`grep -rn "isEnergy" src`)
- Test: GameTest de filet (Review Focus 1–3) s'il manque

**Interfaces:**
- `MachineInventory` (package-private, final) : la `NonNullList<ItemStack>` des emplacements et les règles d'emplacement : `get(int)`, `set(int, ItemStack)`, `remove(int, int)`, `removeNoUpdate(int)`, `isEmpty()`, `clear()`, `size()`, `canPlace(int, ItemStack)`, `slotsForFace(Direction)`, `canTakeThroughFace(int, ItemStack, Direction)`, `fitsInput(...)`, `save`/`load` (via `ContainerHelper`).
- `MachineCrafting` (package-private, final) : `findRecipe`, `resultId`, `outputFits`, `refuel`, `craft`, `input`, et `static boolean isEnergy(ItemStack)` (devient `MachineCrafting.isEnergy` ; les appelants suivent, ou une façade statique d'une ligne reste sur la block entity si plus de trois fichiers l'appellent).
- `MachineBlockEntity` garde : `serverTick`, `ContainerData`, accesseurs, menu, `saveAdditional`/`loadAdditional`, `setChanged`, et l'implémentation de `WorldlyContainer` en délégations d'une ligne vers `MachineInventory`.

- [ ] **Step 1:** filet de tests (voir Review Focus) ; `./gradlew runGameTest` → vert.
- [ ] **Step 2:** créer `MachineInventory`, déplacer le stockage ; compiler → 0 erreur.
- [ ] **Step 3:** créer `MachineCrafting`, déplacer la fabrication ; compiler → 0 erreur.
- [ ] **Step 4:** `./gradlew build` → vert ; `codeQuality` → plus de violation sur les trois classes.
- [ ] **Step 5:** commit `Split the machine block entity into its inventory and its crafting`.

### Task 2: `MachineMenu` → `MachineMenu`, `MachineSlots`

**Files:**
- Create: `menu/MachineSlots.java`
- Modify: `menu/MachineMenu.java`

**Interfaces:**
- `MachineSlots` (package-private, final) : la classe `MachineSlot` (déplacée) et le transfert rapide : `ItemStack quickMove(MachineMenu menu, Player player, int index)`, avec `moveFrom`, `moveIntoMachine`, `mergeIntoInputs`. `moveItemStackTo` étant `protected` dans `AbstractContainerMenu`, `MachineMenu` l'expose à `MachineSlots` par une méthode package-private `boolean move(ItemStack, int from, int to, boolean reverse)`.
- `MachineMenu.quickMoveStack` délègue en une ligne.

- [ ] **Step 1:** créer `MachineSlots`, déplacer le code ; compiler → 0 erreur.
- [ ] **Step 2:** `./gradlew build` → vert ; `codeQuality` → plus de violation sur `MachineMenu` et `MachineSlots`.
- [ ] **Step 3:** commit `Split the machine menu's quick move into its own class`.

### Task 3: les blocs

**Files:**
- Create: `block/SpeakerGrille.java`, `block/SpeakerPlacement.java`, `block/TripodParts.java`, `block/MachineEffects.java` (et `block/SpeakerSupport.java` si la survie commune le demande)
- Modify: `block/LinkedSpeakerBlock.java`, `block/SpeakerBlock.java`, `block/TripodBlock.java`, `block/MachineBlock.java`

**Interfaces:**
- `SpeakerGrille` (package-private, final, sans état) : `static InteractionResult takeOff(BlockState, Level, BlockPos, Player)` (branche « sneak » de `LinkedSpeakerBlock.useWithoutItem`) et `static InteractionResult putOn(ItemStack, BlockState, Level, BlockPos, Player)` (branche grille de `useItemOn`).
- `SpeakerPlacement` (package-private, final, sans état) : le corps de `SpeakerBlock.setPlacedBy` et de `useWithoutItem`.
- `TripodParts` (package-private, final, sans état) : `isPart`, le corps de `playerWillDestroy` et sa clé de message.
- `MachineEffects` (package-private, final, sans état) : le corps d'`animateTick` (particules et sons).
- Les surcharges restent dans les blocs et délèguent ; `super` est appelé là où il l'était.

- [ ] **Step 1:** un bloc à la fois : créer la classe, déplacer, compiler → 0 erreur ; `codeQuality` sur ce bloc.
- [ ] **Step 2:** si un bloc dépasse encore le couplage, sortir aussi ses formes (`getShape`, `getBlockSupportShape`) dans une classe `…Shapes` (ruling).
- [ ] **Step 3:** `./gradlew build` → vert.
- [ ] **Step 4:** commit `Move what is not the vanilla contract out of the blocks`.

### Task 4: `ModBlocks`

Ruling à consigner : la spec prévoyait un registre par famille, ce qui déplace des constantes utilisées 318 fois dans 41 fichiers. Le fan-out de `ModBlocks` vient surtout des types qui construisent les propriétés (`MapColor`, `SoundType`, `NoteBlockInstrument`, `PushReaction`, `UniformInt`, `ConstantInt`, `Equippable`, `EquipmentSlot`, `DataComponents`, `Shapes`, `VoxelShape`…). On sort d'abord ces constructions ; on ne coupe par famille que si le seuil n'est pas atteint.

**Files:**
- Create: `registry/ModBlockProperties.java`
- Modify: `registry/ModBlocks.java`

**Interfaces:**
- `ModBlockProperties` (package-private, final, sans état) : `machine()`, `metal()`, `stone()`, `shale()`, et les propriétés d'objet (l'`Equippable` des enceintes portables, les valeurs d'XP des minerais) aujourd'hui construites dans `ModBlocks`.

- [ ] **Step 1:** copier `src/main/generated` dans le scratchpad (référence du datagen).
- [ ] **Step 2:** créer `ModBlockProperties`, déplacer les constructions ; compiler → 0 erreur.
- [ ] **Step 3:** `./gradlew build` → vert ; comparer `src/main/generated` à la copie → aucune différence.
- [ ] **Step 4:** `codeQuality`. Si `ModBlocks` dépasse encore 20, couper par famille comme dit la spec (`ModSpeakerBlocks`, `ModMachineBlocks`, `ModStoneBlocks`), réécrire les appelants par script, refaire les étapes 3 et 4.
- [ ] **Step 5:** commit `Move the block properties out of the block registry`.

### Task 5: `AcousticSettingsJson` → un lecteur par section

**Files:**
- Create: `config/OcclusionJson.java`, `config/ReverbJson.java`, `config/ProfilesJson.java`
- Modify: `config/AcousticSettingsJson.java`
- Test: tests JUnit existants de la configuration (`grep -rln "AcousticSettingsJson" src/test`) ; s'il n'y en a pas qui relise un fichier complet avec une section mal formée, en écrire un d'abord, vert sur le code actuel.

**Interfaces:**
- `OcclusionJson` (package-private, final, sans état) : `static OcclusionSettings read(JsonObject, Reading)`, avec `readMedia`, `readMaterials`.
- `ReverbJson` : `static ReverbSettings read(JsonObject, Reading)`.
- `ProfilesJson` : `static DeviceProfiles read(JsonObject, Reading)`, `readProfile`, `readDimensions`.
- `AcousticSettingsJson` garde `read`, `write`, `Result`, `Reading` (devient package-private si les lecteurs en ont besoin), `named`.

- [ ] **Step 1:** filet de test si nécessaire ; `./gradlew test` → vert.
- [ ] **Step 2:** créer les trois lecteurs, déplacer le code ; compiler → 0 erreur.
- [ ] **Step 3:** `./gradlew build` → vert ; `codeQuality` → plus de violation sur ces quatre classes.
- [ ] **Step 4:** commit `Split the acoustic settings reader by section`.

### Task 6: Bilan 6c et fin du chantier 6

- [ ] **Step 1:** `./gradlew build` et `./gradlew codeQuality --continue` ; décompte. Aucune des 15 classes de la spec ne doit plus apparaître.
- [ ] **Step 2:** ligne « 6 » au tableau « Avancement » de la spec des règles (remplace les lignes 6a et 6b), nouveau décompte ; rulings dans la section « Décisions » de la spec du chantier 6.
- [ ] **Step 3:** commit `Record the progress of the game classes split`.
