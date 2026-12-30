# L'ampli — spec de conception

Sous-projet « Gamme d'enceintes et amplification », tranche 2 (amplis et puissance), branche b ([SPEC](../../SPEC.md)). Suite des enceintes de maison actives ([2026-12-08-home-speakers-design.md](2026-12-08-home-speakers-design.md)). La limite de puissance (branche c) vient après.

## 1. Objectif

Un ampli se place entre le lecteur et les enceintes, comme dans une vraie sono : lecteur → ampli → enceintes. Les têtes et caissons de soirée deviennent **passifs** : ils ne sonnent que derrière un ampli. Les enceintes de maison restent **actives** (ampli intégré) et se branchent directement sur le lecteur.

### Critères de réussite

- Lecteur → ampli → deux têtes et un caisson, en stéréo : tout joue, la tête de la sortie A joue le canal gauche, celle de la sortie B le canal droit, le caisson G + D.
- Une tête branchée directement sur le lecteur reste muette, et le testeur de réseau dit pourquoi.
- Une enceinte de maison branchée sur une sortie d'ampli reste muette, et le testeur dit pourquoi.
- Les gains, les trois modes et l'interrupteur de l'ampli changent le son tout de suite.
- Un ancien monde se charge sans erreur ; ses têtes et caissons se taisent jusqu'à l'ajout d'un ampli.

### Découpage

| PR | Branche | Contenu | Sections |
|---|---|---|---|
| 1 | `refactor/typed-cable-graph` | Graphe à ports typés et trajet du son, **sans changement de jeu** : les têtes et caissons restent actifs | 3, 4, 8 |
| 2 | `feat/amplifier` | Les deux amplis, leur écran, le filtre passif, les têtes et caissons passifs, le testeur | 5, 6, 7, 8 |

La PR 1 part de `main` une fois les enceintes de maison fusionnées (PR `feat/home-speakers`).

## 2. Décisions

| # | Décision | Écarté |
|---|---|---|
| A1 | Ampli **stéréo** à 4 prises (entrées A et B, sorties A et B), comme un vrai ampli de sono | Ampli à un canal ; ampli à 3 prises (une entrée stéréo) |
| A2 | Un seul câble pour tout (le câble audio actuel) | Câble de signal (XLR) et câble de puissance (Speakon) séparés |
| A3 | Un mauvais branchement est **permis mais muet** ; le testeur dit pourquoi | Refus à la pose ; active derrière un ampli qui sonne quand même |
| A4 | Graphe à **ports typés** parcouru en largeur, plutôt que la ligne d'appareils actuelle | Ampli vu comme deux traversées de la ligne ; deux demi-amplis collés |
| A5 | Gain par canal, trois modes (stéréo, parallèle, bridgé) et interrupteur, sur un écran | Pas de réglage ; gain seul |
| A6 | Deux modèles d'ampli ; leurs watts sont affichés mais **ne changent pas le son** avant la branche c | Watts qui règlent déjà le volume ; un seul modèle |
| A7 | Un nouveau composant, le **filtre passif**, remplace la carte d'ampli dans les recettes des têtes et caissons | Fil de cuivre à la place de la carte |
| A8 | Les enceintes de maison gardent leur recette | Leur ajouter un filtre passif |

## 3. Appareils et ports

`Device` devient une `sealed interface` à trois variantes, en Java pur dans `core.cable` :

| Variante | Données | Ports |
|---|---|---|
| Lecteur | orientation, allumé | 0 = sortie G, 1 = sortie D |
| Enceinte | modèle (`SpeakerKind`), orientation | 0 et 1, traversants |
| Ampli | modèle, orientation, allumé, mode, gain A, gain B | 0 = entrée A, 1 = entrée B, 2 = sortie A, 3 = sortie B |

- Une prise est toujours un numéro (`SocketRef`) ; un câble relie deux prises, une prise tient un câble au plus. Les prises 0 et 1 gardent leur sens actuel, la sauvegarde des câbles ne change donc pas (§ 8).
- Une enceinte est **active** ou **passive** selon son modèle (`SpeakerKind.passive()`). Dans la PR 1, aucun modèle n'est passif.
- Les prises d'une enceinte se traversent : ce qui entre par l'une ressort par l'autre, comme la prise « link » d'une vraie enceinte. Le joueur n'a pas à choisir l'entrée.
- `SocketSpots` reçoit les 4 positions de prise de chaque ampli, pour le rendu des câbles.

## 4. Trajet du son

Une classe de `core.cable` (`SignalFlow`) calcule, pour un lecteur, ce que reçoit chaque appareil de son système. Elle remplace `SocketRef.opposite()` et `CableSystems.output()`.

### 4.1 Signal

Un signal porte :

- un **niveau** : `LINE` (signal, sortie du lecteur) ou `POWER` (puissance, sortie d'ampli) ;
- la **sortie du lecteur** d'où il part (G ou D), qui donne le canal ;
- un **gain** en dB (0 au départ, la somme des gains des amplis traversés) ;
- un **rang** : le nombre d'enceintes déjà traversées depuis le lecteur.

### 4.2 Parcours

On part des deux sorties du lecteur, en largeur. Chaque port n'est traversé qu'une fois : les boucles sont permises et s'arrêtent d'elles-mêmes. Chaque appareil, selon le port d'arrivée et le signal reçu :

| Appareil | Sonne si | Renvoie |
|---|---|---|
| Enceinte active | niveau `LINE` | le même signal, rang + 1, par l'autre prise |
| Enceinte passive | niveau `POWER` | le même signal, rang + 1, par l'autre prise |
| Ampli allumé, entrée en `LINE` | — | `POWER` par ses sorties, selon son mode (§ 4.3), gain du canal ajouté |
| Ampli éteint, entrée en `POWER`, ou arrivée par une sortie | — | rien |
| Lecteur (arrivée par une de ses sorties) | — | rien |

Une enceinte muette renvoie quand même le signal : c'est du câble, rien ne le coupe.

### 4.3 Modes de l'ampli

| Mode | Sortie A | Sortie B |
|---|---|---|
| Stéréo | entrée A, gain A | entrée B, gain B |
| Parallèle | entrée A, gain A | entrée A, gain B |
| Bridgé | entrée A, gain A | rien |

En bridgé, la puissance doublera dans la branche c ; ici le son est celui du mode stéréo sur la sortie A.

### 4.4 Résultat

Pour chaque enceinte du système, soit **elle sonne** (sortie du lecteur, gain, rang), soit **elle est muette** avec une raison :

| Raison | Quand |
|---|---|
| `NO_AMP` | une enceinte passive reçoit un signal `LINE` |
| `ON_AMP` | une enceinte active reçoit un signal `POWER` |
| `FED_TWICE` | l'enceinte reçoit un signal par ses deux prises |
| `AMP_OFF` | le seul signal qui pouvait l'atteindre passe par un ampli éteint |
| `NO_PLAYER` | aucun lecteur n'alimente son système, ou le lecteur est éteint |

- Le canal suit la règle actuelle de la stéréo (`OutputChannel`) : la sortie G donne `LEFT`, la sortie D `RIGHT`, un caisson joue toujours `BOTH`, et tout est `BOTH` en mono.
- Les sorties envoyées aux clients sont les enceintes qui sonnent, avec leur canal et leur gain.

### 4.5 Règles de pose

`ConnectRules` change ainsi :

- **Plus de refus `ALREADY_LINKED`** entre deux appareils d'un même système : le lecteur peut avoir ses deux sorties sur le même ampli. Seul un câble d'un appareil vers lui-même est refusé (`SAME_DEVICE`).
- Toujours un seul lecteur par système (`TWO_PLAYERS`).
- La limite `maxSpeakers` compte les **enceintes** du système, pas les amplis.
- Les bouts libres, attaches et coupures ne changent pas.

## 5. Les amplis

### 5.1 Modèles

| Modèle | Identifiant | Puissance par canal | Bridgé |
|---|---|---|---|
| Ampli compact | `compact_amplifier` | 400 W | 800 W |
| Ampli de tournée | `touring_amplifier` | 1 000 W | 2 000 W |

Les watts sont dans la fiche (`core`) et l'infobulle. Ils ne changent rien au son avant la branche c, qui pourra revoir ces chiffres.

### 5.2 Bloc

- Rack posé face au joueur, comme le lecteur ; étanche (`waterlogged`).
- Avant : deux boutons de gain, une LED marche, une LED de signal par canal (états de bloc `powered`, `signal_a`, `signal_b`). La LED de signal d'un canal s'allume quand sa sortie porte le signal d'un lecteur qui joue : le mode choisit l'entrée, et un gain coupé l'éteint.
- Arrière : les 4 prises, entrées et sorties repérées comme les prises G et D du lecteur.
- Modèle, textures et icônes choisis parmi **4 propositions rendues** avant d'être codés.
- Cassé, il laisse ses câbles en bouts libres comme les autres appareils et garde ses réglages dans l'objet.

### 5.3 Écran

Clic droit sur l'ampli : écran au style vanilla.

- **Marche/arrêt.** Un ampli posé est allumé.
- **Gain A** et **gain B** : un curseur chacun, de « coupé » à 0 dB, affiché en dB, 0 dB par défaut. Le gain baisse la sortie comme le volume du lecteur : force du son et portée. Le volume général reste sur le lecteur.
- **Mode** : trois boutons, stéréo (par défaut), parallèle, bridgé, chacun avec une infobulle traduite.
- Chaque changement part au serveur, qui le garde dans le bloc et renvoie les sorties du système.

### 5.4 Recettes

À l'établi. `f` prise femelle, `A` carte d'ampli, `I` lingot de fer (tag `c:ingots/iron`), `c` circuit simple, `a` ampli compact, `p` puce.

| Objet | Grille | Nombre |
|---|---|---|
| Ampli compact | `fAf` / `IcI` / `fAf` | 1 |
| Ampli de tournée | `IAI` / `AaA` / `IpI` | 1 |

## 6. Enceintes passives

- Les têtes et caissons de soirée (`rubber_top`, `rubber_sub`, `molded_top`, `molded_sub`) deviennent passifs (`SpeakerKind.passive()`).
- Leur LED arrière (`lit`) ne s'allume que si l'enceinte sonne.
- Infobulle : « Passive : à brancher derrière un ampli ». Les enceintes de maison : « Active ».

### 6.1 Filtre passif

Nouveau composant `passive_crossover`, le filtre qui partage le son entre les haut-parleurs d'une enceinte passive.

- Recette à l'établi : `WPW` / ` B ` (`W` fil de cuivre, `P` feuille de plastique, `B` plaque de circuit), 1 filtre. Tout est du palier 1.
- Dans les recettes des têtes et caissons, il remplace la carte d'ampli, à la même place (à droite, dans la disposition de la façade) : tête `ShS` / `GWX` / `SSf`, caisson `SSS` / `GzX` / `SSf` (`X` filtre passif).
- Icône choisie parmi 4 propositions rendues, en partant d'exemples vanilla.
- Pas de tag commun connu pour un filtre : il n'en reçoit pas.

## 7. Testeur de réseau

- Les amplis s'affichent en boîtes remplies, dans une couleur à eux, choisie avec les rendus.
- Une enceinte muette s'affiche en rouge ; son étiquette et le résumé donnent la raison, traduite (« Pas d'ampli », « Active derrière un ampli », « Alimentée deux fois », « Ampli éteint »).
- Les étiquettes « G·2 » gardent leur sens : la sortie du lecteur d'où part le signal, puis le rang de l'enceinte (les amplis ne comptent pas). En parallèle, la sortie B d'un ampli porte la lettre de l'entrée A.

## 8. Réseau, sauvegarde et mondes existants

- `StreamOutputsPayload.Output` gagne le **gain** de la sortie, en dB. Le serveur renvoie les sorties quand un réglage d'ampli change, comme au passage mono/stéréo.
- Les câbles sauvegardés se relisent tels quels. Un appareil sauvegardé porte maintenant sa variante ; un ancien appareil sans variante se relit comme avant (lecteur sans modèle, enceinte avec).
- Dans un monde existant, un système de têtes et de caissons **se tait** jusqu'à l'ajout d'un ampli ; le testeur dit « Pas d'ampli ». À écrire dans les notes de version et dans la SPEC.

## 9. Tests

JUnit, dans `core` :

- trajet du son : chaque raison de silence, les trois modes, le caisson qui joue G + D derrière un ampli, une boucle qui s'arrête, une enceinte alimentée deux fois, le gain qui s'additionne sur le chemin, le rang qui ignore les amplis ;
- règles de pose : G et D du lecteur sur le même ampli permis, câble d'un appareil vers lui-même refusé, les amplis hors de la limite d'enceintes ;
- PR 1 : sans ampli ni enceinte passive, les sorties calculées sont exactement celles d'aujourd'hui (canaux, rangs, ordre).

GameTests :

- un ampli posé, réglé puis cassé garde ses réglages dans l'objet ;
- une tête sans ampli est muette, derrière un ampli elle sonne ;
- une enceinte de maison sur une sortie d'ampli est muette ;
- les recettes des amplis, du filtre, des têtes et des caissons.

Vérification en jeu par l'utilisateur : lecteur → ampli → deux têtes et un caisson en stéréo ; les trois modes ; les gains ; l'ampli éteint ; une tête directement sur le lecteur ; une enceinte de maison sur un ampli ; un ancien monde.

## 10. Hors champ

La limite de puissance et ce qui arrive quand on la dépasse (branche c), l'effet des watts sur le son, des câbles de signal et de puissance séparés, une table de mixage, une sortie « link » d'ampli à ampli, le son surround.
