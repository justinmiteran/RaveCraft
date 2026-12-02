# Chantier 5 : l'état du serveur

Suite de [2026-12-02-java-dev-rules-design.md](2026-12-02-java-dev-rules-design.md), chantier 5.

## Problème

L'état d'un serveur vit dans des champs `static` (32 violations `StaticNonFinalField` et `StaticMutableCollection` dans `src/main`, plus les `SessionNotices` statiques que la règle ne voit pas). Conséquences :

- cet état survit au serveur : un second monde ouvert dans la même session client hérite de restes, d'où les chaînes de `clear()` appelées à l'arrêt ;
- les classes de jeu s'appellent par méthodes statiques, sans dépendances visibles ;
- l'envoi des notices passe par la constante `AudioNotices.SENT` / `CableNotices.SENT`, lue par un point d'entrée Fabric (solution d'attente du chantier 4).

## Décision : l'état est porté par le `MinecraftServer` (option A)

Un mixin `MinecraftServerMixin` ajoute au serveur deux champs, créés à la fin de son constructeur et jetés avec lui :

- `world.ServerParts` : l'état du jeu, lu par `ServerParts.of(server)` à travers l'interface `world.ModServer` que le mixin implémente ;
- `network.NetworkParts` : l'état du réseau (quotas de paquets), lu par `NetworkParts.of(server)` à travers `network.NetworkServer`.

Le mixin est la racine de composition : il crée `NetworkNotices` et le passe au constructeur de `ServerParts`. `Entrypoints`, la constante `SENT` et le point d'entrée `ravecraft:notices` disparaissent.

Deux interfaces distinctes gardent la règle D : `world` ne voit jamais `NetworkParts`.

## Ce que contient chaque objet

- `world.audio.AudioParts` : `SpeakerHosts`, `StreamSessions`, `SpeakerPlayback`, `SpeakerWatchers`, `PlayerOutputs`, `NowPlaying`, `SpeakerHostNotices`, `StreamOutputNotices`. Chacune devient une classe d'instance ; ses champs `static` deviennent des champs d'instance `final`. Les classes du paquet se trouvent entre elles par `AudioParts`, reçu au constructeur. Les appelants extérieurs écrivent `SpeakerHosts.of(server)`, etc.
- `world.cable.CableParts` : `PendingCables`, `NetworkSelections`.
- `config.AcousticConfig` : devient une instance tenue par `ServerParts` (réglages chargés au démarrage du serveur).
- `network.NetworkParts` : les quotas de `SpeakerNetwork` et d'`AudioRelay`, regroupés dans `network.PacketLimits`.

Les méthodes `clear()` et les appels d'arrêt qui ne servaient qu'à vider l'état disparaissent. `SpeakerPlayback.pauseAll` reste : il enregistre la position de lecture avant la sauvegarde.

## Le reste de l'état statique

- `CableNetwork.LISTENERS` et `CableChanges.TOUCHED` deviennent des `Event` Fabric (`EventFactory.createArrayBacked`), la forme idiomatique d'une liste d'écouteurs remplie à l'initialisation.
- `AcousticTags` ne met plus les `TagKey` en cache : `TagKey.create` est déjà interné par Minecraft.
- `BlockAcoustics.BY_SOUND` est construit une fois en `Map` immuable. `FAILED_BLOCKS` (un avertissement par bloc dont la forme ne se lit pas) devient un champ d'instance : `BlockAcoustics` est déjà une classe d'instance qui met ses résultats en cache par état de bloc.
- `SpeakerBackSlots` : les recherches des mods d'accessoires s'inscrivent sur un `Event` Fabric (le premier résultat non vide gagne). Chacune est enveloppée dans une garde qui l'abandonne à sa première `LinkageError`, journalisée une fois.

## Hors périmètre (chantier 7)

`LocalCableClips`, `LocalCableStart`, `SpeakerScreenOpener` et `MachineSounds` sont dans `src/main` mais ne servent qu'au client : le client y installe un crochet ou y range ce qu'il a reçu. Ils iront dans l'objet de session du client avec le chantier 7.

## Décisions

- **`FAILED_BLOCKS` par instance** : chaque `BlockAcoustics` avertit une fois par bloc fautif. Coût si c'est faux : au pire un avertissement de plus par instance.
- **Classes d'instance plutôt que façades statiques** : plus de lignes changées (les GameTests surtout), mais les dépendances deviennent visibles et le chantier 6 découpera des classes d'instance.

- **`SpeakerBackSlots` en `Event` plutôt qu'en constante choisie selon Trinkets** : `src/main` ne peut pas nommer `TrinketsCompat` sans dépendre du mod optionnel, et le GameTest qui vérifie l'abandon d'un finder cassé doit pouvoir en inscrire un. Coût si c'est faux : un finder inscrit par le GameTest reste dans l'`Event` du processus, désactivé après son premier appel.
- **`PacketLimits` sans objet `NetworkParts` autour** : le réseau n'a pas d'autre état par serveur (YAGNI). Coût si c'est faux : une classe à ajouter le jour où il en aura.
- **`SpeakerPlayback.RNG` reste un `static final Random`** : c'est un outil sans état observable, pas de l'état du serveur.

## Tests

- Le comportement ne change pas : les 368 GameTests et les tests JUnit doivent rester verts sans changer ce qu'ils vérifient ; seuls leurs appels changent (`X.of(server)`).
- Deux serveurs ne peuvent pas tourner dans un même GameTest ; un GameTest vérifie à la place que `ServerParts.of(server)` rend toujours le même objet, créé avec le serveur.

## Résultat attendu

- `StaticNonFinalField` et `StaticMutableCollection` : plus aucune violation dans `src/main` hors des quatre classes renvoyées au chantier 7.
- Toutes les règles ArchUnit restent vertes.
