# Chantier 5 : l'état du serveur — plan

Spec : [2026-12-02-server-state-design.md](../specs/2026-12-02-server-state-design.md).

Contraintes : comportement inchangé ; chaque tâche finit par `./gradlew build` vert (368 GameTests) et un commit local ; aucune nouvelle violation `codeQuality` ; pas de push.

## Tâche 1 : le serveur porte l'état

- `world.ModServer` (interface, implémentée par le mixin) : `ServerParts ravecraft$parts()`.
- `world.ServerParts` : `static ServerParts of(MinecraftServer)`, constructeur `(MinecraftServer, AudioNotices, CableNotices)`, accesseurs `audio()`, `cables()`, `acoustics()`.
- `network.NetworkServer` : `NetworkParts ravecraft$network()` ; `network.NetworkParts` : `static of(MinecraftServer)`, `limits()`.
- `mixin.MinecraftServerMixin` : crée les deux à la fin du constructeur de `MinecraftServer`, avec un `NetworkNotices`.
- GameTest `ServerPartsGameTest` : `ServerParts.of(server)` rend le même objet à chaque appel.

## Tâche 2 : audio

- `world.audio.AudioParts` (créé par `ServerParts`) construit et tient `SpeakerHosts`, `StreamSessions`, `SpeakerPlayback`, `SpeakerWatchers`, `PlayerOutputs`, `NowPlaying`, `SpeakerHostNotices`, `StreamOutputNotices`.
- Chaque classe passe en instance, reçoit `AudioParts` (et `AudioNotices` pour celles qui envoient) au constructeur, et gagne `static X of(MinecraftServer)`.
- Les méthodes qui n'avaient pas de serveur sous la main le reçoivent de l'appelant, au plus près (`handle.level().getServer()`, `player.level().getServer()`).
- `SpeakerEvents` délègue à `AudioParts.of(server)` ; les `clear()` disparaissent.
- `AudioNotices.SENT` disparaît.
- GameTests réécrits en `X.of(h.getLevel().getServer())`.

## Tâche 3 : câbles

- `world.cable.CableParts` tient `PendingCables` et `NetworkSelections`, en instances, avec `CableNotices` au constructeur.
- `CableNetwork.LISTENERS` et `CableChanges.TOUCHED` deviennent des `Event` Fabric.
- `CableNotices.SENT`, `Entrypoints` et le point d'entrée `ravecraft:notices` disparaissent.

## Tâche 4 : réseau, acoustique, configuration

- `network.PacketLimits` regroupe les seaux de `SpeakerNetwork` et d'`AudioRelay` ; `NetworkParts` le tient.
- `AcousticConfig` passe en instance tenue par `ServerParts` ; les GameTests qui changent les réglages passent par `AcousticConfig.of(server)`.
- `AcousticTags` sans cache ; `BlockAcoustics.BY_SOUND` immuable, `FAILED_BLOCKS` en champ d'instance.
- `SpeakerBackSlots` : constante choisie selon que Trinkets est chargé.

## Tâche 5 : bilan

- `./gradlew build`, `./gradlew codeQuality --continue`, décompte des violations.
- Ligne 5 du tableau « Avancement » de la spec des règles ; la liste du chantier 7 reçoit `LocalCableClips`, `LocalCableStart`, `SpeakerScreenOpener`, `MachineSounds`.
