# RaveCraft — guide de l'environnement

Mod Fabric `ravecraft` pour Minecraft 26.3. Le cahier des charges et l'avancement sont dans [docs/SPEC.md](docs/SPEC.md). Ce fichier décrit **l'environnement et les règles de travail**.

> RaveCraft ajoute du matériel de sonorisation, de DJ et d'éclairage fonctionnel et réaliste (enceintes, platines, consoles, projecteurs…), avec une progression qui va de l'enceinte portable au soundsystem de festival. Package `com.ravecraft.mod`. Le projet est déjà initialisé : la section suivante ne sert plus.

## Démarrer un nouveau mod (à faire une seule fois)

```bash
cp -r ~/Desktop/Projets/templates/fabric-mod ~/Desktop/Projets/MonMod
cd ~/Desktop/Projets/MonMod
python tools/init_mod.py --modid monmod --package com.moi.monmod --name "Mon Mod"
python tools/textures/gen_textures.py
(cd tools/blockbench-mcp && npm ci)        # serveur MCP blockbench
export JAVA_HOME="/c/Program Files/Eclipse Adoptium/jdk-25.0.5.8-hotspot"
./gradlew build
git init -b main && git add -A && git commit -m "Initial commit from Fabric mod template"
```

`init_mod.py` renomme partout l'id (`ravecraft`), le package (`com.ravecraft.mod`), le préfixe de classe (`RaveCraft…`) et le nom affiché (`RaveCraft`), y compris dans ce fichier. Ensuite :
- écrire le cahier des charges dans `docs/SPEC.md` ;
- remplacer le bloc et l'objet d'exemple (`example_block`, `example_item`, `Cooldown`), ou les garder comme modèles jusqu'au premier vrai contenu ;
- ouvrir le dossier dans IntelliJ, qui importe Gradle et génère les run configs.

## Versions (figées, ne pas changer sans raison)

| Élément | Version | Où |
|---|---|---|
| Minecraft | `26.3` | `gradle.properties` |
| Fabric Loader | `0.20.1` | `gradle.properties` |
| Fabric API | `0.166.2+26.3` | `gradle.properties` |
| Loom | `1.19-SNAPSHOT` (résout en 1.19.x), plugin `net.fabricmc.fabric-loom` | `build.gradle` |
| Gradle | `9.8.2` (wrapper) | `gradle/wrapper/gradle-wrapper.properties` |
| Java | 25 (Temurin) ; daemon Gradle forcé via `gradle/gradle-daemon-jvm.properties` | |
| JUnit | `5.14.4` (BOM) | `gradle.properties` |

Pour monter de version : vérifier les combinaisons sur `https://meta.fabricmc.net/v2/versions/...`, `https://maven.fabricmc.net/.../maven-metadata.xml` et la branche de la version visée de `FabricMC/fabric-example-mod`. Mettre à jour ce tableau et `depends` dans `fabric.mod.json`.

## Machine (Windows 11)

- JDK 25 : `C:\Program Files\Eclipse Adoptium\jdk-25.0.5.8-hotspot`. **Le `java` du PATH est Java 8 et `JAVA_HOME` n'est pas défini.** En ligne de commande, préfixer :
  ```bash
  export JAVA_HOME="/c/Program Files/Eclipse Adoptium/jdk-25.0.5.8-hotspot"
  ```
- IDE : IntelliJ IDEA + plugin *Minecraft Development*. Loom génère les run configs *Minecraft Client*, *Minecraft Server* et *Data Generation*.
- Outils : `gh` (connecté), Node 24, Python 3.14 + Pillow, `fnm` (Node 20 pour le MCP minecraft-dev).
- Ne jamais accepter l'EULA Minecraft à la place de l'utilisateur (`run/eula.txt`).

## Commandes

```bash
./gradlew build          # compile + datagen + tests JUnit + GameTests + jar (build/libs/<modid>-<ver>.jar)
./gradlew test           # tests JUnit purs (package core)
./gradlew runGameTest    # GameTests seuls (serveur headless)
./gradlew codeQuality    # règles de code Checkstyle + PMD + ArchUnit (hors build, job CI séparé)
./gradlew runDatagen     # datagen seul : JSON d'assets/données dans src/main/generated (ignoré par git)
./gradlew runClient      # lance le jeu (préférer la run config IntelliJ)
./gradlew genSources     # (re)décompile Minecraft pour la navigation
python tools/textures/gen_textures.py   # régénère les textures + art/textures/preview/<famille>.png
```

Règle : **ne jamais déclarer une tâche terminée sans `./gradlew build` et `./gradlew codeQuality` verts**. Le build lance `runDatagen` tout seul quand le code ou les ressources ont changé.

## ⚠️ Noms Mojang, pas Yarn

Depuis 26.1, Minecraft n'est plus obfusqué et Fabric utilise les **noms officiels Mojang**. Les noms Yarn (tutoriels ≤ 1.21.11) **n'existent pas** ici.

| Yarn (ancien) | Mojang (à utiliser) |
|---|---|
| `PersistentState` | `SavedData` (`net.minecraft.world.level.saveddata`) |
| `ServerWorld` / `World` | `ServerLevel` / `Level` |
| `Registries` | `BuiltInRegistries` (et `Registries` pour les `ResourceKey`) |
| `CustomPayload` / `PacketCodec` | `CustomPacketPayload` / `StreamCodec` |
| `Identifier.of` | `Identifier.fromNamespaceAndPath` |
| `getWeakRedstonePower` | `getSignal` |
| `DrawContext` | `GuiGraphicsExtractor` |

Datagen Fabric : `FabricModelProvider` (côté client), `FabricBlockLootSubProvider`, `FabricTagsProvider.BlockTagsProvider`, `FabricLanguageProvider`, `FabricRecipeProvider`.

**Avant d'utiliser une classe ou une méthode Minecraft/Fabric, vérifier qu'elle existe.** Trois moyens : le MCP `minecraft-dev`, les sources décompilées, ou le LSP. Les sources décompilées sont dans `.gradle/loom-cache/minecraftMaven/net/minecraft/minecraft-{common,clientOnly}-*/26.3/*-sources.jar` ; les extraire dans le scratchpad pour y faire des `grep`.

Pièges déjà rencontrés :
- Chaque bloc ou objet doit recevoir son id **avant** sa construction : `properties.setId(key)` (voir `ModBlocks.register`).
- GLFW n'est pas sur le classpath de compilation. Pour les touches, utiliser `com.mojang.blaze3d.platform.InputConstants.KEY_*`.
- Les codecs de liste (`ByteBufCodecs.list(max)`) lèvent une exception au-delà de `max`, ce qui déconnecte le joueur. Il faut plafonner les données **avant** l'envoi.
- Un bloc avec `requiresCorrectToolForDrops()` ne lâche rien sans tag d'outil (`mineable/pickaxe`…).

## Serveurs MCP (`.mcp.json`)

| Serveur | Usage |
|---|---|
| `minecraft-dev` | Sources Minecraft (Mojmap), recherche de symboles, validation de mixins. **Premier réflexe** pour toute API vanilla. |
| `context7` | Doc Fabric API et Loom à jour. |
| `intellij` | IDE ouvert sur le projet (`127.0.0.1:64342/stream`) : inspections, run configs, navigation. IntelliJ doit être lancé. |
| `blockbench` | Mode headless sur `./art` : créer et éditer des `.bbmodel`, intégrer des PNG, **rendre un aperçu PNG** pour vérifier visuellement. Prérequis : `npm ci` dans `tools/blockbench-mcp`. |

## Architecture du code

Source sets séparés (Loom `splitEnvironmentSourceSets`) :

- `src/main/java` : code commun et serveur. **Jamais d'import `net.minecraft.client`** ici.
  - `<package>.core` : logique métier **en Java pur**, sans dépendance Minecraft, donc testable en JUnit. Y mettre tout ce qui peut l'être (calculs, graphes, parsers, règles).
  - `<package>.registry` : enregistrement des blocs, objets, block entities, onglets créatifs, composants. Une classe `ModX` par registre, avec `init()` appelé depuis `RaveCraft.onInitialize`.
  - `block`, `blockentity`, `item`, `network`, `world` : la couche Minecraft, qui adapte `core` au jeu.
- `src/client/java` : `client` (rendu, écrans, HUD, touches) et `datagen`. Le datagen tourne côté client : `configureDataGeneration { client = true }`.
- `src/test/java` : tests JUnit 5 de `core`.
- `src/gametest/java` : GameTests (vrai serveur, mod séparé `ravecraft-gametest`, jamais dans le jar livré). Chaque classe doit être déclarée dans `src/gametest/resources/fabric.mod.json`.

Règles de code : vérifiées par `./gradlew codeQuality` (Checkstyle `config/checkstyle/`, PMD `config/pmd/ruleset.xml`, ArchUnit `src/test/java/.../architecture`), détail dans [README.md](README.md). Écrire directement du code conforme : méthodes courtes (complexité cognitive ≤ 15, cyclomatique ≤ 10), au plus deux niveaux de `if` ou de boucles, des constantes nommées dans `core`, `RaveCraft.id(path)` pour les identifiants, `RaveCraft.LOGGER` plutôt que la console, une Javadoc sur chaque classe, chaque méthode publique ou protégée et chaque méthode de plus de 10 lignes (hors tests et mixins), avec `@param` et `@return` sur les méthodes publiques. Pas d'exception fichier par fichier : corriger le code ou, si une règle est fausse pour tout le projet, la changer dans la config.

Principes de conception (SOLID et architecture). Les règles marquées « outil » sont vérifiées par `./gradlew codeQuality` ; les autres le sont en relecture :
- **S, une responsabilité par classe.** Une classe ne mélange pas l'état, le cycle de vie, le réseau et les règles métier. Outil : au plus 400 lignes par fichier et 20 classes utilisées (Checkstyle) ; au plus 25 méthodes, un couplage de 20 classes et pas de `GodClass` (PMD, classes de test dispensées de ces trois règles).
- **O, ouvert à l'extension.** Ajouter un cas, c'est ajouter une entrée (enum, map de handlers, `sealed interface` + `switch`), pas allonger une chaîne de `if` sur un type.
- **L, substitution.** Une sous-classe de `Block`, `BlockEntity`, `Screen`… respecte le contrat vanilla (appel à `super`, codecs, synchronisation).
- **I, petites interfaces.** `core` expose au jeu des interfaces étroites, pas de grosses classes.
- **D, inversion des dépendances.** Dans `core`, les dépendances passent par le constructeur. `world`, `block`, `blockentity` et `item` n'importent jamais `network` : ils signalent les changements par une interface que `network` implémente (outil).
- **Packages (outil, ArchUnit).** Les tests d'architecture (`src/test/.../architecture`, tâche `architectureTest`) vérifient que `core` n'importe ni Minecraft ni le reste du mod, que ses packages et ses familles (`audio`, `mixer`…) ne forment aucun cycle, que `config` n'importe ni `world` ni `network`, que `world` n'importe ni `block`, ni `blockentity`, ni `item`, ni `menu` (il les voit par des interfaces qu'il déclare : `PlacedSpeaker`, `PlacedAmplifier`, `PlacedMixer`, `CableDevice`, `CarriableSpeaker`…), que chaque package de `src/main` n'utilise que ceux permis par le tableau `LAYERS` (y ajouter une entrée est une décision d'architecture, à demander à l'utilisateur ; préférer une interface déclarée par le package du dessous), que les familles de `world` et celles de `client` ne forment aucun cycle, qu'aucune nouvelle paire de packages ne s'importe l'une l'autre, que le son, la bibliothèque et le rendu du client n'importent aucun écran, que `src/main` n'importe jamais le client, et la règle D ci-dessus.
- **État et cycle de vie.** Pas d'état `static` mutable (outil : champ non `final`, ou collection modifiable dans un champ `static`). L'état d'un serveur vit dans un objet créé au démarrage et jeté à l'arrêt. Les événements d'un sous-système (tick, connexion, déconnexion, arrêt) s'enregistrent dans une seule classe.
- **Java moderne.** `record` pour les valeurs, `sealed` et `switch` par motif pour les variantes, collections immuables (`List.copyOf`) aux frontières, `Optional` en retour seulement (outil : jamais en champ ni en paramètre), pas de `null` retourné en silence dans `core`.
- **Testabilité.** Une décision testable (calcul, choix, règle) qui traîne dans `client` ou `world` sort dans `core` avec son test JUnit. Toute nouvelle classe de `core` a son test.

Tags communs (`c:`), partagés avec les autres mods :
- **Utiliser le tag commun dès qu'il existe** : une recette demande le tag, jamais l'objet, et chaque objet ou bloc du mod va dans les tags communs qui lui correspondent.
- **Ne jamais choisir un tag de mémoire** : vérifier son nom dans une source, dans cet ordre, et citer la source dans la spec :
  1. Fabric API, la référence : `ConventionalItemTags`, `ConventionalBlockTags` et `ConventionalBlockItemTags` ([fabric-convention-tags-v2](https://github.com/FabricMC/fabric-api/tree/26.3/fabric-convention-tags-v2/src/main/java/net/fabricmc/fabric/api/tag/convention/v2), branche de la version de Minecraft, ou le jar de sources du cache Gradle) ;
  2. la [doc des tags de NeoForge](https://docs.neoforged.net/docs/resources/server/tags/), qui partage le namespace `c` et donne les règles de nommage ;
  3. le [wiki Fabric](https://wiki.fabricmc.net/community:common_tags) et le code de mods connus (Applied Energistics 2, Refined Storage…), pour les tags d'usage courant.
- Un tag connu de Fabric s'écrit avec sa constante, jamais recréé dans `ModTags`. `ModTags` ne contient que les tags communs absents de Fabric et les tags propres au mod.
- Nouveau matériau sans tag existant : suivre le modèle `c:<catégorie au pluriel>/<matériau>` (`c:ingots/neodymium`, sur le modèle de `c:ingots/iron`), le mettre dans son parent quand celui-ci existe et le traduire. Dire dans la spec que ce tag est déduit de la règle et non officiel.
- Un tag qui change le comportement du mod reste dans le namespace du mod.
- `ConventionTagsTest` vérifie les recettes, les parents et les traductions ; y déclarer chaque objet du mod qui a un tag.

Règles de performance : aucun scan de blocs ou de chunks par tick. Les données dérivées vivent en mémoire et ne sont invalidées que sur événement (placement, casse, voisin). La persistance passe par `SavedData`. Les envois réseau sont plafonnés et à fréquence limitée.

## Ajouter un bloc ou un objet (checklist)

1. Enregistrer dans `registry/ModBlocks` (bloc + `BlockItem`) ou `registry/ModItems`.
2. Texture : une fonction dans `tools/textures/gen_textures.py`, puis régénérer et **regarder l'aperçu de sa famille dans `art/textures/preview/`**.
3. Modèle et blockstate : dans `datagen/model`, une ligne dans `RaveCraftModelProvider` pour un bloc simple (`createTrivialCube`, `generateFlatItem`…), sinon dans la classe de sa famille (`SpeakerModels`, `LinkedSpeakerModels`…), avec les outils communs de `Models`, `ItemModels` et `FaceModels`. Pour une géométrie custom : Blockbench (`art/models`), export JSON dans `assets/<modid>/models/block/`.
4. Loot (`RaveCraftBlockLootProvider`), tags d'outil et tags communs (`RaveCraftBlockTagProvider`, `RaveCraftItemTagProvider`), recette (`RaveCraftRecipeProvider`).
5. Traductions dans `assets/<modid>/lang/en_us.json` **et** `fr_fr.json`.
6. Onglet créatif : ajouter le bloc ou l'objet dans `ModCreativeTabs.displayItems`. Si le modèle 3D rend mal dans l'inventaire, lui donner une icône à plat.
7. Bloc qui reçoit des câbles : enregistrer un `CableRenderer` pour son type de block entity dans `RaveCraftClient`, sinon certains câbles sont invisibles. Ses prises suivent la charte des prises (plus bas).
8. Un test : JUnit si la logique est dans `core`, GameTest si elle dépend du monde.
9. `./gradlew build` (il régénère les JSON), puis vérifier en jeu.

## Assets : textures et modèles

```
art/                                  # SOURCES de travail (non packagées)
  models/*.bbmodel                    #   modèles Blockbench (MCP blockbench)
  textures/                           #   brouillons, palettes, preview/<famille>.png
tools/textures/gen_textures.py        # générateur Pillow : point d'entrée, assemble les familles
tools/textures/<famille>.py           #   une famille par module (amplifiers, mixers…), pixels.py pour la palette
tools/textures/folders.py             #   dossier de chaque texture, par préfixe de nom
src/main/resources/assets/<modid>/
  textures/block/<famille>/*.png       #   amplifier/, mixer/, speaker/home/… ; part/ pour les objets composants
  textures/item/<famille>/*.png
  textures/gui/sprites/widget|icon/   #   sprites d'écran : fenêtres et barres, icônes
  lang/en_us.json, lang/fr_fr.json
  icon.png                            # écrit par gen_textures.py
src/main/generated/                   # SORTIE de runDatagen, ignorée par git : ne jamais éditer à la main
```

**Toutes les textures du mod sont des créations originales**, produites par code dans `tools/textures/gen_textures.py` (Pillow, déterministe) :

- Les matériaux (schiste, minerais, matières premières) sont dans `tools/textures/materials.py`, importé par le générateur. Ajouter une texture : écrire une fonction qui retourne une `Image` 16×16, puis l'enregistrer dans `BLOCKS`, `ANIMATED` (frames + `frametime`, génère le `.png.mcmeta`) ou `ITEMS`.
- Réutiliser la palette `C` et les helpers (`casing`, `inset`, `grain`) pour garder une identité visuelle commune. Définir tôt dans la SPEC un code couleur par rôle.
- Après toute modification, régénérer puis **ouvrir l'aperçu de la famille** (`art/textures/preview/block_amplifier.png`, `item_part.png`…, x8, nom sous chaque texture) pour contrôler visuellement.
- Chaque texture est rangée dans le dossier de sa famille, choisi par `tools/textures/folders.py` d'après le début de son nom. Le datagen et les helpers vanilla la nomment à plat (`block/touring_amplifier_front`) : `datagen/model/Textures` ajoute le dossier à la sortie, lu sur disque, et refuse deux textures de même nom.
- Un modèle dessiné face par face (`block_model.py`) répartit ses faces comme vanilla, en textures 16×16 nommées par côté : `<bloc>_front`, `_back`, `_side`, `_top`, `_bottom`, et les petites pièces dans `<bloc>_parts`. Comme en vanilla (`stonecutter_side`, lutrin), la plus grande face de chaque côté est à sa place sur le bloc, les autres dans l'espace libre autour, sinon dans `_parts` ; le reste est transparent. Une face plus grande qu'un bloc a sa propre texture de 32×32 ou plus.
- Une texture retouchée à la main (Blockbench, Aseprite…) doit être retirée du générateur, sinon elle sera écrasée.

Conventions :
- Textures **16×16 PNG RGBA**, style vanilla : palette limitée, pas de dégradés lisses, ombrage venant du haut-gauche. Animations : bande verticale de frames 16×16 + fichier `.png.mcmeta`.
- Noms en `snake_case`, égaux à l'id du bloc ou de l'objet (suffixes `_front`, `_side`, `_top`, `_on`).
- Blockstates, modèles et `assets/<modid>/items/*.json` sont **générés** par le datagen.
- Référence de style : textures vanilla dans `~/.gradle/caches/fabric-loom/26.3/minecraft-client.jar` (`assets/minecraft/textures/block/` et `item/`). Lecture locale uniquement : **ne jamais copier de texture Mojang dans le mod** (sauf exceptions listées dans `LICENSE-ASSETS.md`). Seules exceptions à ce jour : le fond deepslate des `deepslate_neodymium_ore_*` et le lingot de néodyme, recoloration du lingot de fer, tous deux lus dans le jar par `tools/textures/materials.py`.
- **Toujours partir d'exemples vanilla** : avant de dessiner une texture, extraire les textures vanilla les plus proches, les mesurer (nombre de tons, couleurs du bord, grain), les afficher à côté des propositions et suivre leur direction artistique. Objets : **pas de contour noir**, le bord prend les tons les plus sombres de la matière (plus sombre en bas à droite, plus clair en haut à gauche), 6 à 8 tons proches, lumière en haut à gauche, du grain plutôt que des aplats. Une forme validée se retexture, elle ne se redessine pas.
- Vérifier visuellement chaque modèle et chaque texture (rendu `blockbench` ou `runClient`) avant de le considérer fini. Regarder un modèle de face, **de dos, de côté et avec deux blocs collés**, pour repérer les trous et les écarts.
- **Un écran affiche de vraies valeurs** (niveaux, vumètres, branchements), jamais une animation inventée. Sans signal, l'indicateur reste immobile.

Charte des prises, la même partout où un câble se branche (lecteur, amplis, consoles) :

| Repère | Sens |
|---|---|
| Point orange au-dessus | Gauche, ou canal A |
| Point bleu au-dessus | Droite, ou canal B |
| Point gris au-dessus | Canal d'ampli inutilisé (parallèle, bridgé) |
| Pas de point | Signal sans côté : Aux, lecteur en mono |
| Trait dessous | Sortie ; sans trait, c'est une entrée |
| Couleur du trait | Cuivre : sortie principale (lecteur, ampli, Master) ; vert : Aux ; turquoise : Matrice ; blanc : recopie (répartiteur) |

- Les prises sont posées à nu sur le bloc, sans plaque. Les deux prises d'une paire stéréo de console se touchent.
- Exception : les enceintes gardent leur plaque acier et une ligne de cuivre **entre** leurs deux prises, car on branche sur l'une ou l'autre.
- La popup « Prises » a une base commune pour tous les appareils, montre les prises vues de derrière, placées comme sur le bloc, et garde ses plaques : acier pour les entrées, bord de la couleur du trait pour les sorties.
- Un nouveau type de sortie prend une nouvelle couleur de trait, ajoutée à ce tableau, sur le bloc comme dans la popup.

## Façon de travailler

- Fonctionnalité non triviale : spec dans `docs/superpowers/specs/`, plan dans `docs/superpowers/plans/`, puis exécution tâche par tâche en TDD (test rouge, puis vert, puis build vert).
- Répondre à l'utilisateur en français. Code, commentaires et messages de commit en anglais.
- Tenir `docs/SPEC.md` à jour quand une étape est terminée.

## Git

### Règles absolues

- **Toujours demander avant de pousser.** Aucun `git push` (branche, tag, force-push) sans l'accord explicite de l'utilisateur pour ce push-là. Committer en local est permis ; pousser, non. Même règle pour ouvrir, fusionner ou fermer une pull request, et pour créer une release.
- **Toute fonctionnalité passe par une branche et une pull request.** On ne committe jamais une fonctionnalité directement sur `main`.

### Branches

- Partir d'un `main` à jour : `git switch main && git pull`, puis `git switch -c <type>/<sujet>`.
- Nom : `<type>/<sujet-en-kebab-case>`, en anglais, court. Types :

  | Type | Pour |
  |---|---|
  | `feat/` | une fonctionnalité ou un contenu de jeu (`feat/portable-speaker`) |
  | `fix/` | une correction de bug (`fix/speaker-volume-reset`) |
  | `docs/` | documentation, spec, plan (`docs/audio-core-spec`) |
  | `ci/` | workflows GitHub, build Gradle (`ci/modrinth-publish`) |
  | `refactor/` | restructuration sans changement de comportement |
  | `chore/` | outillage, dépendances, versions |

- Une branche = un sujet. Un sous-projet de la SPEC peut être découpé en plusieurs branches successives.
- Seuls les petits changements de documentation ou de config peuvent aller directement sur `main`, et toujours après accord de l'utilisateur.

### Pull requests

- Titre : en anglais, à l'impératif, comme un message de commit (`Add portable speaker`).
- Description : en français, suivant le modèle [.github/pull_request_template.md](.github/pull_request_template.md) : résumé, changements, tests, vérification en jeu, liens vers la spec et le plan, checklist.
- Avant de demander la fusion : `./gradlew build` vert en local, CI verte, `docs/SPEC.md` à jour.
- Fusion : **squash merge** (un commit par PR sur `main`, titre de la PR comme message), puis suppression de la branche. La fusion est faite par l'utilisateur, ou par Claude seulement sur sa demande explicite.

### Commits et dépôt

- Messages de commit en anglais, à l'impératif.
- **Aucune attribution à Claude** : pas de ligne `Co-Authored-By: Claude …` dans les commits, pas de « Generated with Claude Code » dans les pull requests ni les releases.
- Ignorés : `build/`, `.gradle/`, `.idea/`, `run/`, `logs/`, `node_modules/`, `src/main/generated/` (refait par le build : jar, `runClient`, `runServer` et `runGameTest` en dépendent).
- Dépôt **public** `justinmiteran/RaveCraft`. Code sous LGPL-3.0-only (`LICENSE`, `COPYING`), assets sous CC BY-NC-SA 4.0 (`LICENSE-ASSETS.md`).
- `main` est protégée sur GitHub : CI `build` verte obligatoire, pull request requise (l'admin peut pousser directement les petits changements), force-push et suppression interdits, conversations résolues avant fusion. Seul le squash merge est autorisé ; les branches fusionnées sont supprimées automatiquement.
- Le workflow `code-quality` (`.github/workflows/quality.yml`) lance `./gradlew codeQuality` dans un job séparé, sur chaque pull request et chaque push sur `main` ou `develop`.
- La CI GitHub (`.github/workflows/build.yml`) lance `./gradlew build` sur chaque pull request et chaque push sur `main` (pas sur les push des autres branches, déjà construites par leur PR) et publie le rapport des tests JUnit et des GameTests (check « Test results »). Les GameTests écrivent leur XML dans `build/test-results/gameTest/` (propriété `fabric-api.gametest.report-file` dans `build.gradle`).
- Versions : `mod_version` dans `gradle.properties`, publiées en poussant un tag `vX.Y.Z` (workflow `release.yml`). Procédure dans [docs/RELEASING.md](docs/RELEASING.md), vue d'ensemble de la CI/CD dans [README.md](README.md).
