# Chantier 4 : le jeu ne parle plus au réseau — plan

**Spec :** [2026-12-02-world-network-inversion-design.md](../specs/2026-12-02-world-network-inversion-design.md)

**Contraintes**
- Le format des paquets ne change pas.
- `./gradlew build` reste vert à chaque tâche.
- `codeQuality` ne gagne aucune violation, et `gameLogicSendsNoPackets` passe au vert à la tâche 3.

## Tâche 1 : types entrants

- `SpeakerCommandPayload.Command` devient `world.audio.SpeakerCommands.Command`. Son codec devient `SpeakerCommandPayload.COMMAND_CODEC`.
- `QueueAddPayload.NewEntry` devient `world.audio.SpeakerCommands.NewEntry`. Son codec devient `QueueAddPayload.NEW_ENTRY_CODEC`.
- Les appelants (client, GameTests, tests) changent d'import.
- **Vérification** : `./gradlew compileTestJava compileGametestJava`, puis les tests de `network.payload`.

## Tâche 2 : interfaces d'envoi et types sortants

- **`world.audio`** :
  - les records `NowPlayingNotice`, `SpeakerHostNotice`, `StreamOutputsNotice` (et `Output`), `StreamOrder`, `SpeakerState` (et `Entry`) ;
  - l'interface `AudioNotices` avec la constante `SENT`.
- **`world.cable`** :
  - les records `NetworkView` (et `Entry`) et `PendingStart` ;
  - l'interface `CableNotices` avec la constante `SENT`.
- **Payloads** : ils réutilisent ces types imbriqués et gagnent un `of(...)`.
- **`network.NetworkNotices`** implémente les deux interfaces. L'entrypoint `ravecraft:notices` est déclaré dans `fabric.mod.json`.

## Tâche 3 : brancher les classes de `world`

- Les 8 classes émettrices passent par `AudioNotices.SENT` ou `CableNotices.SENT`.
- Les notices gardées en mémoire deviennent les records de `world`.
- **Vérification** : `./gradlew build`, puis `architectureTest` : `gameLogicSendsNoPackets` est vert.

## Tâche 4 : cycle de vie

- `world.audio.SpeakerEvents.init()` reprend de `SpeakerNetwork` les événements de connexion, de déconnexion, de tick et d'arrêt des classes audio, ainsi que `SpeakerHosts.init()`.
- `RaveCraft.onInitialize` l'appelle.
- **Vérification** : `./gradlew build` (GameTests compris) et `./gradlew codeQuality`.
- Mettre à jour l'avancement dans la spec des règles, puis committer.
