# Chantier 4 : le jeu ne parle plus au réseau

Date : 2026-12-02. Branche : `chore/java-dev-rules`. Chantier 4 de [2026-12-02-java-dev-rules-design.md](2026-12-02-java-dev-rules-design.md).

## Problème

La règle ArchUnit `gameLogicSendsNoPackets` est rouge. Dix classes de `world` importent `network` :

- elles fabriquent des payloads et appellent `Net.send` : `NowPlaying`, `SpeakerHostNotices`, `StreamOutputNotices`, `SpeakerPlayback`, `SpeakerWatchers`, `StreamSessions`, `NetworkSelections` et `PendingCables` ;
- `SpeakerCommands` reçoit des types de payload entrants : `SpeakerCommandPayload.Command` et `QueueAddPayload.NewEntry`.

`NowPlaying`, `SpeakerHostNotices` et `StreamOutputNotices` gardent aussi des payloads en mémoire.

Par ailleurs, `SpeakerNetwork` enregistre les événements de connexion, de tick et d'arrêt des classes de `world`. Le cycle de vie du jeu est donc câblé dans le réseau.

## Décisions

1. **Interfaces d'envoi côté jeu.**
   - `world.audio.AudioNotices` couvre :
     - le morceau joué ;
     - l'hôte d'une enceinte ;
     - les sorties d'un lecteur ;
     - l'ordre de démarrer ou d'arrêter un flux ;
     - le morceau retiré ;
     - l'enceinte fermée ;
     - l'état d'une enceinte ;
     - la fin de session.
   - `world.cable.CableNotices` couvre la vue du réseau (envoyée ou effacée) et le câble en cours de pose (commencé ou arrêté).
   - Leurs méthodes prennent des types du jeu, jamais un payload, et aucun paramètre `Optional`.
2. **Types du jeu dans `world`.**
   - Les valeurs que les payloads transportaient sont définies dans `world` : `SpeakerCommands.Command`, `SpeakerCommands.NewEntry`, `NowPlayingNotice`, `SpeakerHostNotice`, `StreamOutputsNotice` (et sa `Output`), `StreamOrder`, `SpeakerState` (et son `Entry`), `NetworkView` (et son `Entry`), `PendingStart`.
   - Les payloads les réutilisent comme composants, ou se construisent depuis eux avec `XPayload.of(...)`.
   - Les codecs restent dans `network`. Le format envoyé sur le réseau ne change pas.
3. **Implémentation.**
   - `network.NetworkNotices` implémente les deux interfaces, avec `Net.send`.
   - `fabric.mod.json` la déclare comme entrypoint `ravecraft:notices`.
   - Chaque interface lit son implémentation une seule fois avec `FabricLoader.getEntrypoints`, dans une constante `SENT`.
   - Il n'y a ni setter ni champ statique modifiable, et `world` n'importe jamais `network`.
   - Au chantier 5, l'objet d'état du serveur recevra l'implémentation par son constructeur, et la lecture de l'entrypoint ira à la racine de composition.
4. **Cycle de vie.**
   - `world.audio.SpeakerEvents` enregistre en un seul endroit les événements de connexion, de déconnexion, de tick et d'arrêt des classes audio.
   - `SpeakerNetwork` ne garde que la réception des paquets et ses limites de débit (et leur nettoyage).

## Hors périmètre

- La disparition de l'état statique : chantier 5.
- Le découpage des grosses classes : chantier 6.

## Tests

- **Ce qui le prouve** : `gameLogicSendsNoPackets` passe au vert.
- **Ce qui ne doit pas casser** :
  - les tests de codec de `network.payload` (format inchangé) ;
  - les GameTests qui lisent les notices (`NowPlayingGameTest`, `AudioRelayGameTest`, `StreamOutputsGameTest`).
- **Nouvelles classes** : aucune n'est ajoutée à `core`, donc pas de nouveau test JUnit.
