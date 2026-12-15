# La popup des prises — spec de conception

Suite de l'ampli ([2026-12-09-amplifier-design.md](2026-12-09-amplifier-design.md)). Branche `feat/socket-popup`, partie de `feat/amplifier`.

## 1. Objectif

Depuis l'écran de l'ampli ou du lecteur, un bouton « Prises » ouvre une popup qui montre l'arrière du bloc : chaque prise, ce qui y est branché, et pourquoi un branchement ne marche pas. Le joueur comprend son câblage d'un coup d'œil, sans sortir le testeur de réseau.

### Critères de réussite

- Ampli en parallèle, un câble sur l'entrée B : un triangle orange sur l'entrée B, et l'infobulle dit que l'entrée est ignorée dans ce mode.
- Une enceinte de soirée sur une sortie d'ampli : triangle orange, l'infobulle dit qu'une enceinte active ne joue pas derrière un ampli.
- Lecteur en stéréo avec la seule prise G branchée : triangle sur D, « la droite ne sort nulle part ».
- Une prise qui transporte le son a sa LED allumée et son badge de canal (G, D ou M).
- Sans survol, la popup ne montre presque pas de texte : noms des prises, icônes, badges, fils.

## 2. Décisions

| # | Décision | Écarté |
|---|---|---|
| P1 | Un bouton « Prises » dans l'écran de l'ampli et dans celui du lecteur | Clic sur le bloc ; popup pour les enceintes (elles n'ont rien de compliqué sur leurs prises) |
| P2 | Mise en page « arrière du bloc » : une plaque plate au milieu, les entrées décrites à gauche, les sorties à droite, un fil de la couleur du câble de chaque prise à sa description | Texture arrière du bloc (trop lourde) ; liste ; cartes ; colonnes |
| P3 | Peu de texte : icônes, badges et triangles d'alerte ; le détail dans une infobulle au survol | Tout écrit en clair |
| P4 | Le serveur calcule le rapport des prises et l'envoie ; le client ne fait qu'afficher | Calcul côté client (il n'a pas le graphe des câbles) |
| P5 | Le calcul vit dans `core` (Java pur, testé en JUnit) | Calcul dans `world` |
| P6 | Le client redemande le rapport toutes les secondes tant que la popup est ouverte | Envoi poussé à chaque changement (plus de code pour un écran rarement ouvert) |

## 3. Ce que montre la popup

Fenêtre grise du lecteur (`speaker/window`), 240 × 150, titrée « Prises : <nom du bloc> ». En haut à droite, un badge cuivre donne le réglage du bloc : `Stéréo`, `Parallèle` ou `Bridgé` pour l'ampli, `Stéréo` ou `Mono` pour le lecteur. Un bandeau sombre en creux occupe le centre ; un bouton vanilla « OK » ferme la popup (Échap aussi).

**Prises.** Au milieu du bandeau, sans plaque (charte des prises, spec [2026-12-14-mixing-console-design.md](2026-12-14-mixing-console-design.md) §3.6). Les prises sont des carrés 9 × 9 au contour orange (A, G) ou bleu (B, D), le trou sombre ; un trait souligne les sorties, en cuivre (vert pour l'Aux d'une table). « Entrées » est écrit à gauche des prises, « Sorties » à droite. Ampli : 2 entrées et 2 sorties. Lecteur : 2 sorties.

**Une étiquette par prise.** Entrées à gauche, sorties à droite ; prise A ou G en haut, B ou D en bas (le lecteur n'a que la rangée du haut). Une étiquette contient :

1. une LED 5 × 5 (`led_on` si un signal passe par la prise, sinon `led_off`) et le nom de la prise en orange ou en bleu ;
2. une rangée d'icônes 9 × 9 :
   - l'appareil au bout du câble : lecteur, ampli, tête, caisson, enceinte de soirée, enceinte portable, enceinte de maison ; un tiret gris si la prise est libre ;
   - `x2`, `x3`… s'il y a plusieurs enceintes à la suite sur cette sortie ;
   - le badge de canal : `G`, `D` ou `M` (mono, ou caisson qui joue G + D), seulement si la prise transporte le son du lecteur ;
   - un triangle orange si au moins une alerte (section 4) vise la prise.

**Fil.** De la prise à son étiquette, en équerre, de la couleur du câble (2 px, la ligne du bas plus sombre). Pas de fil pour une prise libre.

**Infobulle** (vanilla) au survol d'une prise ou de son étiquette :

1. `<prise> : <appareil>` en blanc, ou `<prise> : libre` ;
2. `<n> blocs de câble, vers le <direction>` en gris (clé existante `hud.ravecraft.network.length` pour le nombre) (direction sur 8 points : nord, nord-est…) ;
3. `<n> enceintes à la suite` en gris, s'il y en a plusieurs ;
4. chaque alerte en orange, avec ce qu'il faut faire.

## 4. Règles des alertes

Une prise porte au plus une alerte par ligne du tableau. L'ordre du tableau est l'ordre d'affichage.

| Alerte | Bloc et prise | Condition |
|---|---|---|
| `ignored_input` | Ampli, entrée B | Un câble est branché et le mode est parallèle ou bridgé |
| `cut_output` | Ampli, sortie B | Un câble est branché et le mode est bridgé |
| `amp_off` | Ampli, sorties | Un câble est branché et l'ampli est éteint |
| `channel_off` | Ampli, sortie | Un câble est branché et le gain du canal est « coupé » |
| `active_on_amp` | Ampli, sortie | Une enceinte de la chaîne est muette pour `Mute.ON_AMP` |
| `passive_on_player` | Lecteur, sortie | Une enceinte de la chaîne est muette pour `Mute.NO_AMP` |
| `fed_twice` | Sortie | Une enceinte de la chaîne est muette pour `Mute.FED_TWICE` |
| `side_missing` | Lecteur, sortie | Le lecteur est en stéréo, l'autre sortie est branchée et celle-ci est libre |

« La chaîne » d'une sortie : les enceintes atteintes en suivant les câbles depuis cette prise, sans passer par un autre ampli ni revenir au bloc.

Textes de l'infobulle (fr, en, clés `screen.ravecraft.sockets.warning.<id>`) :

| Id | fr | en |
|---|---|---|
| `ignored_input` | Ignorée en mode %s | Ignored in %s mode |
| `cut_output` | Coupée en mode bridgé | Off in bridged mode |
| `amp_off` | L'ampli est éteint | The amp is off |
| `channel_off` | Le gain de ce canal est coupé | This channel's gain is off |
| `active_on_amp` | Enceinte active : branche-la sur le lecteur | Active speaker: plug it into the player |
| `passive_on_player` | Enceinte passive : il lui faut un ampli | Passive speaker: it needs an amp |
| `fed_twice` | Une enceinte reçoit le son deux fois | A speaker gets the sound twice |
| `side_missing` | En stéréo, ce côté ne sort nulle part | In stereo, this side goes nowhere |

## 5. Données (`core`)

Package `core.sockets`, sans dépendance Minecraft.

- `SocketLine(int socket, boolean lit, Peer peer, Channel channel, List<SocketWarning> warnings)`, où `Peer` est une `sealed interface` : `Peer.Free` ou `Peer.Linked(PeerKind kind, int count, int color, int lengthBlocks, Compass direction)` (pas d'`Optional` en champ, règle du projet).
- `PeerKind` : `PLAYER`, `AMP`, `TOP`, `SUB`, `PARTY`, `PORTABLE`, `HOME`, tiré de `Device` et de `SpeakerKind`.
- `Channel` : `NONE`, `LEFT`, `RIGHT`, `MONO`.
- `SocketWarning` : les 8 alertes de la section 4.
- `Compass` : 8 directions plus `VERTICAL` (blocs l'un au-dessus de l'autre, l'infobulle ne donne alors pas de direction) ; `Compass.of(dx, dz)` prend l'angle du vecteur horizontal entre les deux blocs, nord = −z.
- `SocketReport(Setting setting, List<SocketLine> lines)`, où `Setting` vaut `STEREO`, `MONO`, `PARALLEL` ou `BRIDGED` : le badge du titre.
- `SocketReports.of(CableGraph graph, Flow flow, DevicePos pos, boolean stereo)` rend le `SocketReport` du bloc, avec la liste des `SocketLine`, une par prise, dans l'ordre des prises. `stereo` est le réglage du lecteur du réseau (`ChannelLayout`), lu par `world`.

Calculs :

- **Longueur** : `Segment.units()`, le nombre de blocs de câble que le testeur affiche déjà.
- **Direction** : de la prise vers le bloc à l'autre bout du câble.
- **Allumé** : une entrée d'ampli est allumée si elle est dans `flow.ampInputs()` ; une sortie d'ampli si l'ampli est allumé et que le canal est alimenté (`GainScale.fed`) ; une sortie du lecteur si une enceinte de sa chaîne sonne.
- **Canal** : `Flow` doit dire quelle sortie du lecteur arrive sur chaque entrée d'ampli. `Flow.ampInputs` devient une `Map<SocketRef, Integer>` (entrée → sortie du lecteur 0 ou 1) ; `ampsWithSignal` garde sa signature. Le canal d'une entrée est `LEFT`/`RIGHT` selon cette sortie, `MONO` si le lecteur est en mono. Une sortie d'ampli prend le canal de l'entrée que son mode lui envoie. Une sortie du lecteur : `LEFT`, `RIGHT` ou `MONO`.
- **Nombre** : les enceintes de la chaîne (section 4).

## 6. Réseau

- `SocketsRequestPayload(BlockPos pos)`, client → serveur.
- `SocketsPayload(BlockPos pos, SocketReport report)`, serveur → client. Liste plafonnée à 4 lignes, 8 alertes par ligne, avant l'envoi (piège des codecs de liste).
- Le lecteur s'ouvre par l'id de son enceinte ; son écran connaît la position du bloc quand le lecteur est posé (via `SpeakerHost.Block`) et n'affiche pas le bouton sinon.
- Le serveur ne répond que si le joueur est à portée d'interaction du bloc (même règle que `AmplifierSettingsPayload`), que le chunk est chargé et que le bloc est un ampli ou un lecteur. Au plus une réponse toutes les 10 ticks par joueur.
- Le client redemande toutes les 20 ticks tant que la popup est ouverte.
- `network` reste le seul à connaître les payloads : `world` expose une fonction « rapport des prises de ce bloc » que le handler appelle.

## 7. Client

- `SocketsPopup` dessinée par-dessus l'écran, comme `FoldersPopup` : fond assombri, fenêtre, clics bloqués dessous.
- Bouton : un `IconButton` 15 × 15 avec une nouvelle icône `sockets` (deux prises), à gauche du bouton marche de l'ampli et du lecteur.
- Icônes 9 × 9 générées dans `gen_textures.py` (section GUI, `speaker/…`) : `peer_player`, `peer_amp`, `peer_top`, `peer_sub`, `peer_party`, `peer_portable`, `peer_home`, `warning`, `sockets`. Vérifiées dans `preview.png`.
- Le badge de canal et le badge de réglage sont dessinés par code (fond, lettre blanche, bord bas plus sombre).
- Traductions en et fr : noms des prises (`Entrée A`, `Sortie G`…), textes de l'infobulle, alertes, badges.

## 8. Tests

- JUnit `SocketReportsTest` : un cas par ligne du tableau de la section 4 ; prise libre ; chaîne de 3 enceintes (`count = 3`) ; canal d'une sortie en parallèle (les deux = celui de l'entrée A) ; mono.
- JUnit `CompassTest` : les 8 directions et les bords.
- JUnit `SignalFlow` / `Flow` : l'entrée d'ampli garde la sortie du lecteur qui l'alimente.
- JUnit : aller-retour du codec de `SocketsPayload`, et plafonnement des listes.
- GameTest : un ampli relié à un lecteur ; la fonction de `world` rend l'entrée A branchée vers le lecteur.

## 9. Hors périmètre

- Popup pour les enceintes.
- Débrancher ou modifier un câble depuis la popup.
- Mise à jour poussée par le serveur.
