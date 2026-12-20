# Testeur de réseau — conception

Sous-projet « Gamme d'enceintes et amplification », tranche 1 (enceintes reliées), item « Voir le réseau d'un système » de `docs/SPEC.md`. Branche `feat/network-tester`, basée sur `feat/cable-laying` (elle a besoin des bouts libres).

## 1. But

Un système (un lecteur, ses enceintes, les câbles, leurs attaches et leurs bouts libres) devient vite difficile à suivre : câbles derrière les murs, chaînes longues, bouts libres oubliés. Le joueur veut **choisir un système et le voir en entier**, à travers les blocs, pour comprendre ce qui est branché à quoi.

Choix de l'utilisateur (2026-12-01) : proposition A (surbrillance à travers les murs), avec un **objet dédié** et une sélection **par clic sur un élément du système** ; la surbrillance reste **tant que l'objet est en main** ; en plus, un **résumé** et une **étiquette au-dessus de chaque appareil**. Dessin de l'objet : variante **A1 « sonde »** (boîtier gris, écran cyan avec un tracé de signal, bouton en cuivre, voyant, sonde en cuivre sur un fil court en haut à droite).

## 2. L'objet

- Id `ravecraft:network_tester`, nom « Testeur de réseau » / « Network Tester », pile de 1.
- Texture 16 × 16 plate : la grille A1 retenue, ajoutée à `tools/textures/` (palette + grille, comme `cable_parts.py`). Modèle `generateFlatItem`.
- Recette sans forme : `ravecraft:plastic_casing`, `ravecraft:display_screen`, `ravecraft:simple_circuit`, `ravecraft:copper_wire`. Débloquée par n'importe lequel de ses ingrédients (comme les autres recettes du mod).
- Tag commun : `c:tools` (`ConventionalItemTags.TOOLS`, fabric-convention-tags-v2 4.10.5, branche 26.3), déclaré dans `ConventionTagsTest`.
- Onglet créatif : juste après le câble audio.
- Infobulle : une ligne grisée « Clic droit sur un appareil, une attache ou un bout libre pour voir son système ».

## 3. Gestes

Testeur en main principale :

| Geste | Effet |
|---|---|
| Clic droit sur un appareil relié (lecteur, enceinte reliée) | sélectionne son système |
| Clic droit sur une attache (même visée que les gestes du câble, `ClipHit.REACH`) | sélectionne le système du câble |
| Clic droit sur un bout libre ou sa queue (visée large de `LooseAim`) | sélectionne le système de l'appareil où ce câble est branché |
| Clic droit sur un autre élément | change de système |
| Clic droit dans le vide, ou sur un bloc qui n'appartient à aucun système | efface la sélection |

- Le testeur ne modifie jamais rien : il ne pose, ne coupe, ne reprend aucun câble, et le clic ne fait rien d'autre (pas d'ouverture d'écran, pas de bloc posé).
- La sélection s'efface quand le testeur quitte la main principale, au changement de dimension, à la mort, à la déconnexion, et quand l'élément d'ancrage disparaît sans laisser de système (voir §4).
- Un appareil seul, sans aucun câble, n'est pas un système : le clic efface la sélection et affiche « Rien n'est branché ici ».

## 4. Le système sélectionné

- Le serveur garde, par joueur, **une ancre** : la position d'un appareil du système (`DevicePos`). Pour une attache ou un bout libre, c'est l'appareil où ce câble est branché.
- Le système est l'ensemble des appareils reliés à l'ancre de proche en proche par des câbles, dans les deux sens, plus tous les câbles et bouts libres qui partent de ces appareils. `CableGraph.system(pos)` ne suffit pas (il ne suit que les sorties d'un lecteur) : `NetworkSnapshot` fait son propre parcours sur `CableGraph.segments(pos)` et `allLoose()`.
- Si l'appareil d'ancrage est cassé, l'ancre passe à un autre appareil du même système s'il en reste un ; sinon la sélection s'efface.
- Un câble coupé qui sépare le système en deux : la sélection suit la moitié qui contient l'ancre.

## 5. Ce que le joueur voit

Tant que le testeur est en main et qu'un système est sélectionné, pour ce joueur seulement :

Révision du rendu après l'essai en jeu (2026-12-02) : le premier rendu (tout en cyan, traits fins, étiquettes longues) ressemblait à une vue de débogage et devenait illisible dans un réseau dense. L'utilisateur a choisi les propositions **A (une couleur par sortie)** et **C (ce que je vise ressort)**.

- **Couleurs** : sortie 1 du lecteur en bleu, sortie 2 en orange, le lecteur en ivoire, un système sans lecteur en gris-cyan. Une enceinte prend la couleur de sa sortie, un câble celle de l'enceinte qu'il alimente (`ChainPlace` : sortie et place dans la chaîne, calculées par `NetworkSnapshot` et envoyées dans le paquet).
- **Appareils** : une boîte remplie de leur couleur, transparente, avec un contour épais, visible à travers les blocs.
- **Câbles** : un trait épais de la couleur de la sortie, qui suit la même courbe que le câble (`ClippedCurve`, chaînette entre chaque attache), visible à travers les blocs.
- **Attaches** : un petit carré cuivre à chaque attache.
- **Bouts libres** : la portée qui finit sur le bout libre et sa queue en rouge, en pointillés.
- **Étiquette au-dessus de chaque appareil**, tournée vers le joueur, dans la couleur de sa sortie :
  - le lecteur : son nom ;
  - une enceinte derrière un lecteur : une étiquette courte, sortie et place, « 1·2 » pour la 2ᵉ enceinte de la sortie 1 ;
  - un système sans lecteur : pas d'étiquette.
- **Appareil visé** (`AimPick`, à travers les blocs, jusqu'à 64 blocs) : l'appareil le plus proche du viseur, dans un cône étroit.
  - rien de visé, ou le lecteur visé : tout est en couleur pleine ;
  - une enceinte visée : elle, le lecteur et le chemin entre eux (les enceintes et câbles avant elle sur sa sortie, `NetworkFocus`) restent en couleur pleine ; le reste devient pâle et perd son étiquette ;
  - l'enceinte visée montre son étiquette complète : « 1·2 Tête série 2 » (ou son nom seul hors d'un système avec lecteur).
- **Résumé** en haut de la barre d'objets (élément du HUD, pas le message de la barre d'action qui s'efface), par exemple :
  - « Lecteur · 3 enceintes · 1 bout libre · 42 blocs de câble » ;
  - « Pas de lecteur · 2 enceintes · 18 blocs de câble » ;
  - avec « (partiel) » quand le système dépasse les plafonds du §6.
- Longueur de câble : somme des distances droites entre points voisins (prise, attaches, prise ou dernière attache), arrondie au bloc.
- Distance d'affichage : comme les câbles, 64 blocs.
- Les parties du système dans des chunks non chargés chez le joueur sont dessinées sans sol (chaînette libre) ; elles sont quand même comptées dans le résumé.

## 6. Réseau

- Paquet serveur → client `NetworkViewPayload` : la liste des appareils (position, nom à afficher, rang ou rien, est-ce le lecteur), la liste des câbles (points d'ancrage en coordonnées du monde : départ, attaches, arrivée ; bout libre ou non ; position de la dernière attache pour la queue), et le résumé (nombres, longueur, partiel).
- Paquet vide (ou drapeau) pour effacer la sélection.
- **Plafonds appliqués avant l'envoi** : 64 appareils, 128 câbles, 4 096 points d'ancrage au total. Au-delà, on coupe et le résumé porte « (partiel) ». Les comptes du résumé, eux, sont exacts.
- **Mises à jour** : quand le réseau de câbles change (pose, coupe, attache perdue, appareil cassé ou posé, bout libre repris), les sélections dont le système contient un appareil touché sont marquées à refaire ; le serveur renvoie au plus **2 fois par seconde** par joueur. Aucun calcul par tick hors de ces sélections marquées.
- Le serveur ne vérifie la main du joueur qu'une fois par tick pour les joueurs qui ont une sélection (pas de scan de blocs).

## 7. Découpage du code

- `core` (Java pur, testé en JUnit) :
  - `NetworkSnapshot` : à partir d'un `CableGraph` et d'une ancre, construit les appareils avec leur rang, les câbles avec leurs points et le résumé ; applique les plafonds.
  - les rangs (parcours depuis le lecteur) et la longueur.
- `world` : `NetworkSelections` (ancre par joueur, marquage, envoi limité), branché sur les événements de `CableNetwork` et sur les départs/morts/changements de dimension.
- `item` : `NetworkTesterItem` (clic dans le vide) ; les clics sur un bloc passent par `NetworkTesterGesture` (`world`, `UseBlockCallback`, comme `HandClipGesture`), qui réutilise `ClipHit` et la visée large de `LooseAim`.
- `network` : `NetworkViewPayload` et son `StreamCodec`.
- client : `NetworkViewRenderer` (même technique de dessin à travers les blocs que `SoundViewRenderer`), étiquettes, résumé dans le HUD, état effacé quand le testeur quitte la main ou au changement de monde.
- Texture, modèle, recette, tags, traductions `en_us` et `fr_fr`.

## 8. Messages (anglais / français)

| Clé | Français |
|---|---|
| `item.ravecraft.network_tester` | Testeur de réseau |
| `item.ravecraft.network_tester.tooltip` | Clic droit sur un appareil, une attache ou un bout libre pour voir son système |
| `message.ravecraft.network.nothing` | Rien n'est branché ici |
| `hud.ravecraft.network.player` | Lecteur |
| `hud.ravecraft.network.no_player` | Pas de lecteur |
| `hud.ravecraft.network.mute.player_off` | Lecteur éteint (enceinte derrière un lecteur éteint ; « Pas de lecteur » reste pour une enceinte qu'aucun lecteur n'alimente) |
| `hud.ravecraft.network.speakers` | %s enceinte(s) (forme singulier/pluriel) |
| `hud.ravecraft.network.loose` | %s bout(s) libre(s) |
| `hud.ravecraft.network.length` | %s blocs de câble |
| `hud.ravecraft.network.partial` | (partiel) |

Les clés exactes suivent celles déjà utilisées par le mod ; le plan les fixe.

## 9. Tests

- JUnit (`core`) :
  - rangs : chaîne simple, deux sorties, système sans lecteur ;
  - résumé : nombre d'enceintes, de bouts libres, longueur arrondie ;
  - plafonds : un système de 70 appareils est coupé à 64 et marqué partiel, les comptes restent exacts ;
  - un bout libre apparaît avec sa dernière attache ;
  - codec du paquet : aller-retour, et liste trop longue refusée avant l'envoi.
- GameTests :
  - clic sur un appareil, sur une attache, sur un bout libre : la bonne ancre ;
  - clic dans le vide : sélection effacée ;
  - câble coupé pendant la sélection : le système renvoyé ne contient plus l'autre moitié ;
  - appareil d'ancrage cassé : l'ancre passe à un autre appareil, ou la sélection s'efface ;
  - testeur rangé : plus rien n'est envoyé ;
  - le testeur ne change jamais le nombre de câbles du monde.
- En jeu : la surbrillance à travers un mur, les étiquettes, le résumé, un grand système (partiel), un bout libre en rouge.

## 10. Hors sujet

Modifier un système depuis le testeur, le montrer aux autres joueurs, une carte ou un écran de schéma, des mesures audio (niveau, phase).
