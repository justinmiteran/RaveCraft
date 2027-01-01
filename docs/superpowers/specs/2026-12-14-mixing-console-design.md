# Table de mixage — design

Sous-projet « Gamme d'enceintes et amplification », tranche 2, branche d ([SPEC](../../SPEC.md)). Elle suit l'ampli ([2026-12-09-amplifier-design.md](2026-12-09-amplifier-design.md)) et sa limite de puissance ([2026-12-10-amp-power-limit-design.md](2026-12-10-amp-power-limit-design.md)).

Il s'agit de la **table de mixage de sonorisation**, l'outil de l'ingé son. La **console DJ** (crossfader, pré-écoute de platines, sortie Booth) n'est pas concernée : elle reste dans le matériel DJ (SPEC §3.2), pour plus tard.

## 1. But

Aujourd'hui, un lecteur envoie un seul mélange stéréo à toutes ses enceintes. Après cette branche, une table de mixage se place entre les sources et les amplis, et fait ce que fait une vraie table :

- **plusieurs sources en même temps** : plusieurs lecteurs (et plus tard des consoles DJ ou des platines), chacun sur sa voie ;
- **les retours** : un mélange pour la salle (Master) et d'autres mélanges pour la scène (Aux), avec des volumes indépendants ;
- **les zones** : des mélanges différents pour plusieurs endroits, par exemple la piste plus forte que le bar (Aux, Matrices) ;
- **le réglage du son** : égaliseur, filtres, porte de bruit, compresseur, limiteur et effets (réverbération, délai).

Critères de réussite :

- deux lecteurs sur deux voies d'une table, Master vers un ampli : on entend les deux morceaux mélangés, chacun à son fader ;
- un Aux réglé *avant fader* vers un autre ampli : baisser le fader d'une voie ne change pas ce qu'elle envoie dans cet Aux ;
- le limiteur du Master tient la somme sous son seuil ;
- les vumètres suivent le vrai son ;
- le joueur qui a l'écran ouvert entend une voie en PFL dans son casque, et les autres joueurs n'entendent rien de différent ;
- trois blocs analogiques côte à côte donnent une table de 5 voies avec un seul Master, sur le bloc de droite.

## 2. Décisions

| # | Question | Choix |
|---|---|---|
| M1 | Quelle console | La table de mixage de sonorisation (B). La console DJ reste dans le matériel DJ, pour plus tard |
| M2 | Usages | Les quatre usages d'une vraie table : retours, zones, plusieurs sources, réglage du son |
| M3 | Modèles | Deux : **table analogique** et **console numérique** (A) |
| M4 | Taille | Des **modules** : chaque bloc est une tranche de voies, et les blocs du même modèle côte à côte, dans le même sens, **fusionnent automatiquement** (A). Pas de câble de liaison |
| M5 | Master | Un seul Master G/D par table, sur le **bloc de droite vu de face**, recalculé dynamiquement |
| M6 | Câble d'un Master qui disparaît | Il se débranche et pend en bout libre (B) |
| M7 | Réglage | Un **écran** (clic droit), qui défile horizontalement (A). Pas de commandes sur le bloc |
| M8 | Voies | **Stéréo** uniquement : prises G et D. La prise G sert d'entrée mono quand elle est seule (A) |
| M9 | Où se fait le mélange | **Chez chaque joueur** : le serveur n'envoie que les réglages et le schéma de mélange (A) |
| M10 | Comment le moteur mélange | **Un vrai mélange en bus** : les flux sont additionnés avant les traitements de bus et l'ampli, et chaque groupe d'enceintes reçoit une seule source (A). Le refactor du moteur se fait dans sa propre PR |

Non retenus :

- **sortie directe par voie** (direct out) : elle sert surtout à l'enregistrement multipiste, qu'on ne fait pas. Pour envoyer une source seule ailleurs, un Aux où seule cette voie est montée fait la même chose, sans ajouter une prise par voie ;
- **commandes sur le bloc** (viser un fader et le tourner à la molette) : peu pratiques avec beaucoup de voies, et beaucoup de travail ;
- **voies mono** : elles servent aux micros et aux instruments, absents du mod. À ajouter avec un futur micro ;
- **délai d'alignement des enceintes** : le son direct n'a pas de temps de trajet dans le moteur (voir SPEC, étape 3).

## 3. Les blocs

### 3.1 Modèles et tranches

| | Table analogique | Console numérique |
|---|---|---|
| Voies stéréo par bloc | 2 | 2 |
| Aux par bloc (sortie mono, 1 prise) | 1 | 1 |
| Matrices par bloc (sortie stéréo, 2 prises) | — | 1 |
| Effets intégrés | 1 par table (sur le bloc Master) | 2 par bloc |
| Prises à l'arrière d'un bloc | 4 entrées + 1 Aux ; bloc Master : 2 entrées + 1 Aux + 2 Master | 4 entrées + 1 Aux + 2 Matrice ; bloc Master : 2 entrées + 1 Aux + 2 Matrice + 2 Master |

Une Matrice neuve joue le Master : une enceinte branchée dessus sonne tout de suite.

Exemples : une table de 5 voies = 3 blocs analogiques (le bloc Master n'a qu'une voie, voir 3.3) ; une console de 15 voies = 8 blocs, analogiques ou numériques. Une vraie table de 16 voies fait 60 à 80 cm de large, soit plusieurs blocs.

### 3.2 Fusion

- Des blocs du **même modèle**, voisins par une face latérale et **tournés dans le même sens**, forment une seule table. Un bloc d'un autre modèle ou tourné autrement coupe la table.
- Les voies sont numérotées **de gauche à droite vu de face**, bloc par bloc. Les Aux, les Matrices et les effets aussi.
- La table fusionnée est recalculée sur événement seulement : pose, casse ou rotation d'un bloc de table. Aucun scan par tick.
- Taille maximale : 8 blocs (15 voies). Un 9e bloc commence une nouvelle table. Un bloc posé à côté d'une table pleine, à gauche comme à droite, forme sa propre table : les tables déjà là ne changent jamais. Entre deux tables trop longues pour n'en faire qu'une, il rejoint celle de gauche. La limite entre deux tables est leur bloc Master, qui termine toujours la sienne.

### 3.3 Le Master

- Seul le **bloc de droite vu de face** porte la section Master et ses 2 prises Master G/D. Une table d'un seul bloc est à la fois tranche et Master.
- Le rôle est dans l'état du bloc (`master`, comme `stereo` sur le lecteur). La texture arrière ne montre les prises Master que sur ce bloc.
- Poser un bloc à droite déplace le Master sur lui. Casser le bloc de droite le remet sur le bloc qui est désormais à droite. Casser un bloc au milieu coupe la table en deux, et chaque morceau a son Master.
- Sur la table **analogique**, la section Master prend la place de la voie de droite du bloc Master : ce bloc n'a qu'une voie (la voie de gauche), plus le fader Master et son vumètre. Une table de n blocs a donc 2n − 1 voies. Sur la console **numérique**, c'est pareil : le bloc Master donne sa voie de droite à la section Master, et garde son Aux et sa Matrice.
- Quand un bloc perd le rôle Master au profit d'un autre bloc de la table (un bloc posé à droite), les câbles de ses prises Master **suivent le rôle** et se rebranchent sur les mêmes prises du nouveau bloc Master, avec leurs attaches. Un câble qui deviendrait trop long se débranche et pend en bout libre, comme quand on casse un appareil (les règles des bouts libres s'appliquent : aucun câble ne disparaît). Quand un bloc analogique gagne le rôle, les câbles de sa voie de droite se débranchent de la même façon.
- Les **réglages du Master** (Master, DCA, scènes) suivent le rôle : ils passent au nouveau bloc Master. Casser le bloc Master donne le niveau du Master et les DCA au bloc qui prend le rôle ; les scènes partent dans l'objet cassé. Quand une table se coupe en deux, le morceau qui garde l'ancien bloc Master garde ses réglages, et l'autre repart des réglages par défaut.

### 3.4 Apparence du bloc analogique (choisie sur propositions)

- Pupitre incliné en caoutchouc noir, comme l'ampli compact : un bord avant de 2 px, un plan incliné à 22,5°, un mur arrière de 9 px. Sur le plan : par voie un fader et deux boutons en relief ; sur le bloc Master, à droite, un fader Master à capuchon rouge et un vumètre G/D (orange et bleu).
- Les côtés sont unis avec un grain léger. Chaque côté est **une seule face** dont les pixels au-dessus de la pente sont transparents (le jeu passe seul la face en rendu découpé) ; ses pixels montent un peu sous le plan incliné, dont le bord lisse cache l'escalier de pixels.
- Au plus **8 cubes par bloc** (6 pour le Master) : corps, dessus du mur arrière, plan incliné, faders et boutons.
- À l'arrière, la charte des prises (3.6). Bloc normal : voie de droite et voie de gauche (vu de face) en haut, sortie Aux en bas. Bloc Master : sortie Master G/D à la place de la voie de droite.
- Source de la maquette : `art/proposals/mixer/` (script de maquette du concept retenu, non livré).

### 3.5 Voies stéréo

- Chaque voie a une prise **G** et une prise **D**.
- Si seule la prise G est branchée, la voie copie G des deux côtés : c'est l'entrée mono, comme sur une vraie table.
- Un lecteur en mono envoie le même signal sur ses deux sorties : branché en G et D, il donne du mono centré, que la balance déplace.

### 3.6 Charte des prises

La même partout où un câble se branche. Les prises du lecteur, des amplis et des tables sont posées à nu sur le bloc, sans plaque.

| Repère | Sens |
|---|---|
| Point orange au-dessus | Gauche, ou canal A |
| Point bleu au-dessus | Droite, ou canal B |
| Point gris au-dessus | Canal d'ampli inutilisé (parallèle, bridgé) |
| Pas de point | Signal sans côté : Aux, lecteur en mono |
| Trait dessous | Sortie ; sans trait, c'est une entrée |
| Couleur du trait | Cuivre : sortie principale (lecteur, ampli, Master) ; vert : Aux ; turquoise : Matrice |

Les deux prises d'une paire stéréo de table se touchent. Les **enceintes** gardent leur plaque acier et leur ligne de cuivre entre les deux prises : on branche sur l'une ou l'autre. La popup « Prises » a une base commune pour le lecteur, l'ampli et les tables ([spec de la popup](2026-12-10-socket-popup-design.md), section 3) : elle montre tous les blocs de la table, vus de derrière, et garde ses plaques, plus lisibles à plat : acier pour les entrées, bord cuivre pour les sorties principales, bord vert pour l'Aux, bord turquoise pour la Matrice.

## 4. Les réglages

Tous les traitements sont de vrais calculs sur le son, faits par le jeu de chaque joueur (§5). Ils vivent dans `core`, en Java pur, testés en JUnit.

### 4.1 Une voie

| Réglage | Table analogique | Console numérique |
|---|---|---|
| Gain d'entrée | −20 à +20 dB | −20 à +20 dB |
| Coupe-bas | Bouton, 80 Hz | Réglable de 20 à 400 Hz |
| Porte de bruit | — | Seuil de −60 à 0 dB, profondeur de 0 à 60 dB |
| Compresseur | — | Seuil de −60 à 0 dB, ratio de 1:1 à 20:1, attaque de 1 à 100 ms, relâchement de 20 à 1000 ms, gain de rattrapage de 0 à 20 dB, indicateur de réduction |
| Égaliseur | 3 bandes fixes : 80 Hz, 2,5 kHz, 12 kHz, ±15 dB | 4 bandes paramétriques : fréquence de 20 Hz à 20 kHz, gain ±15 dB, largeur (Q) de 0,3 à 10. Les bandes extrêmes peuvent aussi être en plateau |
| Balance | ✓ | ✓ |
| Départs Aux | Un bouton par Aux | Un bouton par Aux |
| Départs effets | 1 | 2 |
| Mute | ✓ | ✓ |
| PFL | ✓ | ✓ |
| Fader | −∞ à +10 dB | −∞ à +10 dB |
| Vumètre | ✓ | ✓ |

Ordre de traitement dans une voie : gain → coupe-bas → porte de bruit → compresseur → égaliseur → mute → fader → balance. Les départs *avant fader* partent après l'égaliseur et avant le mute et le fader ; les départs *après fader* partent après la balance.

La porte de bruit et le compresseur suivent la **somme** de la voie (tous les lecteurs branchés dessus), les deux côtés ensemble pour que l'image stéréo ne bouge pas, au volume que le joueur entend.

### 4.2 Les sorties et la section Master

| Élément | Table analogique | Console numérique |
|---|---|---|
| Master G/D | Fader et vumètre | Fader, égaliseur, limiteur, vumètre |
| Aux (mono) | Niveau ; départ avant ou après fader | Pareil, avec égaliseur et limiteur |
| Matrice (stéréo) | — | Mélange du Master et des Aux, un niveau par source |
| Effets | 1 réverbération (salle, hall, plaque), retour réglable | 2 effets au choix : réverbération, ou délai avec tempo tapé à la main |
| DCA | — | 4 groupes : un fader commande plusieurs voies |
| Scènes | — | 8 mémoires de tous les réglages de la table |

Réglages des sorties de la console numérique :

| Réglage | Plage | Au départ |
|---|---|---|
| Égaliseur du Master et d'un Aux | Les 4 bandes d'une voie | Plat |
| Limiteur du Master et d'un Aux | Seuil de −60 à 0 dB, relâchement de 20 à 1000 ms | Coupé, −3 dB, 150 ms |
| Matrice | Fader, niveau du Master, un niveau par Aux de la table : −∞ à +10 dB | 0 dB, Master à 0 dB, Aux coupés |

- Ordre sur le Master et un Aux : somme et fader → retours des effets (réverbération d'une table analogique : Master seulement) → égaliseur → limiteur → vumètre.
- Un limiteur par sortie : les deux côtés du Master reçoivent la même réduction, pour que l'image stéréo ne bouge pas. Son seuil compte au volume que le joueur entend, comme celui du compresseur.
- Une Matrice prend ses sources **après** leur fader, leur égaliseur et leur limiteur. Son côté gauche prend la gauche du Master, son côté droit la droite, et chaque Aux, mono, va des deux côtés. Elle n'a ni égaliseur ni limiteur.

Le retour d'un effet entre dans le Master (et dans les Aux selon leur réglage), comme une voie stéréo sans prise. Sur la table analogique, le retour de la réverbération n'entre que dans le Master.

Réglages des effets de la console numérique :

| Réglage | Plage | Au départ |
|---|---|---|
| Effet | Réverbération ou délai | Le premier d'un bloc est une réverbération, le second un délai |
| Réverbération | Salle, hall, plaque | Salle |
| Temps du délai | 20 à 2000 ms | 375 ms |
| Répétitions du délai | 0 à 90 % | 40 % |
| Retour dans le Master | −∞ à +10 dB | 0 dB |
| Retour dans chaque Aux | −∞ à +10 dB | Coupé |
| Départ d'une voie vers chaque effet | −∞ à +10 dB | Coupé |

- Les effets sont numérotés bloc par bloc, de gauche à droite : 16 au plus pour 8 blocs. Départs et retours suivent le bloc de leur effet quand la table change.
- Un départ part après la coupure et le fader de la voie, sans la balance. Un Aux est mono : il reçoit la moitié de chaque côté d'une voie stéréo, comme pour ses départs directs.
- Une Matrice reçoit les effets par le Master et les Aux qu'elle mélange.
- Couper un départ ou un retour laisse la traîne s'éteindre. Changer le temps d'un délai, ou le genre d'un effet, se fait en fondu.
- Délai : le premier écho arrive un temps plus tard, à plein niveau ; chacun des suivants garde du précédent le pourcentage de répétitions.
- Tempo tapé : le temps est la moyenne des 4 derniers écarts. Plus de 2 s sans appuyer, et le compte recommence ; un seul appui ne change rien.

DCA de la console numérique :

- 4 par table, chacun de −∞ à +10 dB, à 0 dB au départ. Pas de bouton de coupure : le bas du fader coupe.
- Une voie entre dans autant de DCA qu'on veut. Leurs niveaux s'ajoutent en décibels à son fader, qui ne bouge pas ; un seul DCA coupé la rend muette.
- Un DCA agit là où le fader agit : Master, Aux en Post, départs vers les effets et vumètre de la voie. Les Aux en Pre et le PFL l'ignorent.

Scènes de la console numérique :

- 8 mémoires par table. Une scène garde tous les réglages de chaque bloc, du Master et des DCA, mais ni les câbles ni le PFL.
- Nom de 16 caractères au plus ; sans nom, la fenêtre montre « Scène 5 ». Enregistrer de nouveau dans une mémoire garde son nom.
- Enregistrer dans une mémoire pleine demande un second appui (« Remplacer ? »). Rappeler agit tout de suite, comme sur une vraie console.
- Les blocs d'une scène se comptent depuis le Master, à droite : après l'ajout ou le retrait d'un bloc, chacun retrouve ses réglages, et ses départs leurs Aux et leurs effets. Un bloc que la scène ne connaît pas garde les siens.
- Les scènes suivent le rôle Master. Une table coupée en deux les garde du côté de l'ancien bloc Master. Un bloc posé qui prend le rôle apporte celles de son objet seulement si la table n'en a aucune. Deux tables réunies gardent les scènes du Master de droite ; s'il n'en a pas, il prend celles de l'autre.
- En créatif, casser un bloc qui garde des scènes fait tomber son objet, comme une boîte de Shulker pleine.
- Pas de passage en fondu d'une scène à l'autre, ni de voies protégées d'un rappel, ni de copie vers une autre table.

### 4.3 La pré-écoute (PFL)

Seul le joueur qui a **l'écran de la table ouvert** entend les voies en PFL, dans son casque : sans spatialisation, par-dessus le son de la salle, prises avant le fader. Les autres joueurs n'entendent rien de différent. Fermer l'écran coupe le PFL. Le PFL n'est pas sauvegardé.

## 5. Le moteur de son

### 5.1 Mélange en bus (PR `refactor/bus-render`)

Aujourd'hui, chaque lecteur est une session de rendu, avec une source sonore par groupe d'enceintes. Le moteur passe au rendu par **bus** :

- un **flux** (le morceau d'un lecteur, décodé) alimente des **nœuds** de traitement ;
- un **bus** additionne les signaux qui y arrivent, puis applique son traitement ;
- une **sortie d'ampli** applique le gain et la saturation de l'ampli sur la somme qu'elle reçoit ;
- chaque **groupe d'enceintes** reçoit **une seule source**, alimentée par le signal de sa sortie (canal G, D ou somme selon le mode, comme aujourd'hui).

**Amendement (plans, vrai jusqu'à `feat/mixer-effects`) :** tous les traitements de la table analogique sont linéaires (gain, filtres, égaliseur, balance, faders, départs, réverbération). Pour eux, traiter chaque flux à part puis additionner dans l'air donne exactement le même son que tout additionner d'abord. La table analogique se rend donc flux par flux, sans bus partagé. Le vrai mélange en bus de plusieurs flux n'est nécessaire que pour les traitements non linéaires de la console numérique : limiteurs de sortie, compresseur sur une somme. Il arrive avec elle. La saturation d'un ampli vient de sa charge en watts (spec de la limite de puissance), pas du niveau du son : deux lecteurs ne la font pas monter.

**Depuis `refactor/table-bus`**, les bus sont partagés : les flux qui arrivent sur une même sortie de table sont additionnés sur le fil audio, et chaque groupe d'enceintes branché sur une table joue une seule source, quel que soit le nombre de lecteurs. Un lecteur seul sur une table garde le même son, sauf le point 3 pendant un branchement. Petites différences acceptées :

1. Un morceau qui démarre alors qu'un autre joue déjà sur la table s'entend jusqu'à 0,4 s plus tard (la profondeur de la file de son).
2. Brancher un câble qui réunit deux systèmes déjà en lecture relance l'un des deux : jusqu'à 0,4 s de silence, puis un fondu de 20 ms. La réverbération en cours de celui-là est perdue.
3. Un groupe d'enceintes branché sur une table déjà en lecture s'entend jusqu'à 0,4 s plus tard.
4. Un ampli en surcharge sature la somme, et non plus chaque morceau à part.
5. Deux lecteurs à des volumes différents sur les mêmes enceintes : le plus faible garde la portée du plus fort, et un changement de volume met jusqu'à 0,4 s à s'entendre.
6. Les vumètres de la table montrent la vraie somme, volume du lecteur compris, même pour un lecteur seul : un lecteur à 50 % se lit 6 dB plus bas qu'avant. Le PFL garde son niveau.
7. Un lecteur arrêté d'un coup s'entend encore jusqu'à 0,4 s si un autre joue sur les mêmes enceintes : son morceau est déjà dans la file commune.
8. Tout près d'un système puissant, le volume entendu est plafonné. Deux lecteurs à 100 % et 50 % pouvaient y sonner aussi fort l'un que l'autre ; maintenant le second reste 6 dB plus bas, et remonte quand le premier s'arrête.

Sans table, un lecteur devient « un flux → un bus → ses sorties ». Cette PR ne change rien à ce qu'on entend, et ses tests le vérifient. Elle rend exacts ce qui agit sur une somme (limiteurs, saturation d'ampli, effets), réduit le nombre de sources sonores (une par groupe d'enceintes et non plus une par lecteur et par groupe), et donne le vrai signal aux vumètres.

### 5.2 Réseau

- Le serveur envoie le **schéma de mélange** : quel flux arrive sur quelle voie de quelle table, et quelle sortie de table alimente quelles entrées d'amplis, puis quelles enceintes. Il l'envoie sur événement (câble, bloc, mode, marche), comme les sorties d'un lecteur aujourd'hui.
- Il envoie les **réglages** d'une table quand ils changent, avec un débit limité comme pour l'ampli, aux joueurs à portée.
- Chaque joueur ne mélange que les tables qu'il peut entendre.
- Le débit audio ne change pas : les flux des lecteurs restent les mêmes.

### 5.3 Trajet du signal

- Nouvel appareil **table de mixage** dans le graphe de câbles (modèle, orientation, rôle Master).
- Le trajet suit : lecteur → entrée de voie → sortie de table (Master, Aux, Matrice) → ampli → enceintes.
- On peut **chaîner des tables** : l'Aux d'une table vers une voie d'une autre.
- Une **boucle** (une sortie qui revient, directement ou non, vers une entrée de la même chaîne) est coupée : toute la chaîne se tait, et la popup « Prises » et le testeur affichent « Boucle ». Un câble entre deux blocs d'une même table est refusé au branchement comme un câble d'un appareil vers lui-même (`same_device`) : une table est une seule console.
- Une table n'a pas d'interrupteur : elle est toujours en marche. Sans source, elle ne transporte rien.

### 5.4 Puissance

Une sortie de table se branche sur l'entrée d'un ampli comme une sortie de lecteur. La charge d'un canal d'ampli se calcule toujours d'après ses enceintes et son gain (spec de la limite de puissance). La saturation s'applique désormais à la somme de ce que reçoit le canal.

**Note pour la console numérique :** aujourd'hui, la saturation dépend seulement de la charge en watts, comme si le morceau était toujours au maximum. Avec le mélange en bus, elle pourra suivre le vrai niveau du son, calculé chez chaque joueur sur la somme que reçoit le canal : les passages calmes restent propres, les coups forts grésillent, et deux lecteurs saturent ensemble. La protection (compte à rebours, coupure, sauvegarde) reste décidée par le serveur d'après les watts.

## 6. Sauvegarde

- Chaque bloc garde les réglages de **ses** voies, Aux, Matrices et effets. Le bloc Master garde le Master, les DCA et les scènes.
- Un bloc cassé garde ses réglages dans l'objet, comme l'enceinte. L'objet du bloc Master garde aussi les scènes.
- Les scènes sont à part des réglages : jusqu'à 64 blocs de réglages, trop lourds pour partir à chaque bouton tourné. Le serveur les garde, les enregistre et les rappelle sur une petite demande ; les joueurs ne reçoivent que le nom de chaque mémoire et si elle est pleine.

## 7. Découpage

| PR | Contenu |
|---|---|
| `refactor/bus-render` | Rendu par bus (§5.1). Aucun changement audible |
| `feat/mixer-block` | Bloc analogique, fusion, rôle Master, prises, trajet du signal à l'unité (plusieurs lecteurs par table), boucles, popup « Prises », modèle et recette |
| `feat/mixer-settings` | Réglages et écran : gain, coupe-bas, égaliseur, balance, mute, fader, départs Aux avant et après fader, Master, vumètres, sauvegarde et envoi des réglages, rendu flux par flux |
| `feat/mixer-effects` | Réverbération intégrée et PFL dans le casque. Charte commune des prises (3.6) sur le lecteur, les amplis, la table analogique et la popup « Prises » |
| ✅ `refactor/table-bus` | Les flux d'une table additionnés sur le fil audio avant les traitements d'une somme. Aucun changement audible, sauf les petites différences du §5.1 |
| ✅ `feat/digital-block` | Bloc de la console numérique : modèle, fusion, Master, prises, recette |
| ✅ `feat/digital-channel` | Une voie numérique : coupe-bas réglable, porte de bruit, compresseur, égaliseur paramétrique, et l'écran |
| ✅ `feat/digital-outputs` | Égaliseur et limiteur du Master et des Aux, Matrices |
| ✅ `feat/digital-effects` | 2 effets par bloc, dont le délai à tempo tapé, et leurs retours dans les Aux |
| ✅ `feat/digital-scenes` | DCA et scènes |

La console numérique, prévue d'abord en une seule PR (`feat/digital-console`), est découpée en six, chacune avec son plan.

## 8. Tests

- **JUnit (`core`)** : chaque traitement (coupe-bas, égaliseurs, porte de bruit, compresseur, limiteur, réverbération, délai), l'ordre des traitements d'une voie, les départs avant et après fader, la somme des bus, la répartition d'une table fusionnée (voies, Aux, rôle Master), le trajet du signal, la détection des boucles.
- **GameTests** : fusion et séparation des blocs ; le Master qui se déplace et ses câbles qui se débranchent en bouts libres ; sauvegarde des réglages dans le bloc et dans l'objet.
- **Rendu** (`refactor/bus-render`) : à réglages égaux, un lecteur sans table donne le même signal qu'avant.

## 9. Visuel

Avant de dessiner : 3 ou 4 propositions rendues pour chaque bloc (façade et arrière) et pour l'écran, dans le style vanilla, et l'utilisateur choisit.

Écran de la table analogique choisi : la fenêtre grise de l'ampli, une tranche creusée par voie, sans texte à gauche (repères « EQ », « Aux » et « Rev » dans la tranche). **Chaque commande a une infobulle** : nom et valeur, puis à quoi elle sert (« Aux 2 : −6 dB », « Envoi de la voie 1 vers Aux 2 »). Boutons rotatifs gris clair au trait sombre, sans contour, entourés de 9 points allumés dans la couleur du rôle jusqu'à la valeur : cuivre pour le gain, bleu pour l'égaliseur, vert pour les Aux, violet pour la réverbération, acier pour la balance (encadrée d'un G orange et d'un D bleu). Les départs Aux d'une voie sont une grille de 2 de large (une ligne pour 2 Aux, 4 lignes au plus pour 8 Aux) : la tranche grandit avec le nombre d'Aux. Sur un écran trop bas, les faders raccourcissent ; si la fenêtre ne tient toujours pas, la taille d'interface baisse d'autant de crans qu'il faut tant que l'écran de la table est ouvert, puis reprend celle du joueur. Mute (« M ») et PFL (« P ») sont côte à côte au-dessus du fader. Les tranches Aux (Pre/Post, fader, vumètre) font une demi-hauteur et se rangent sur 2 lignes dans l'ordre de lecture. La tranche Master porte en haut la réverbération (curseur à 3 crans Salle/Hall/Plaque et bouton de retour), puis le fader Master et les vumètres G/D. La fenêtre défile horizontalement. Le départ Rev, le PFL et la section réverbération du Master arrivent avec `feat/mixer-effects` ; leur place est gardée dès `feat/mixer-settings`. Maquette : `art/proposals/mixer-screen/mock10.py`.

Bloc numérique choisi : faders à plat devant, écran relevé à 45° derrière (12 px de haut), un fin rebord en haut. Par voie, l'écran montre un bandeau cuivre, un vumètre et une courbe ; le Master a un bandeau gris clair. À l'arrière : les voies (ou le Master) en haut ; en bas la Matrice à gauche et l'Aux à droite, vus de derrière. Maquette : `art/proposals/digital-mixer/`.

L'écran du bloc montre de **vraies valeurs** : le niveau de chaque voie et des deux côtés du Master, tel que le joueur l'entend, et la courbe du vrai égaliseur de chaque voie (grave, médium, aigu : le point le plus fort de chaque zone). Sans signal, les vumètres restent éteints. L'icône d'inventaire est à plat.

> La fenêtre de la console numérique a été redessinée : voir [2026-12-22-digital-mixer-screen-design.md](2026-12-22-digital-mixer-screen-design.md). Les trois paragraphes qui suivent décrivent la première version.

Écran de la console numérique choisi : **une page par traitement**. En haut, la page de la tranche choisie (voie : Entrée, Gate, Comp, EQ, Envois ; Aux et Master : EQ, Limiteur, et Retours pour un Aux ; Matrice : Sources) ; en bas, les tranches de la couche choisie (Voies, Bus, DCA) et le Master, toujours visible ; les onglets Effets et Scènes ont leur page. Les tranches reprennent celles de la table analogique : numéro en cuivre et voyant, M et P sur les voies seulement, Pre/Post dans la tranche Aux, G et D sur le Master, curseur à 3 crans pour la réverbération. Couleurs ajoutées : turquoise pour la Matrice, gris clair pour les DCA. La fenêtre ne montre que ce qui marche : Voies, Bus (les Aux) et Effets depuis `feat/digital-channel`, les pages des sorties et les Matrices (dans la couche Bus, après les Aux) depuis `feat/digital-outputs`, les 2 effets par bloc depuis `feat/digital-effects` , les DCA et les scènes depuis `feat/digital-scenes` : toutes les couches y sont.

Pages des effets : « Effets » montre deux effets côte à côte (Réverb ou Délai, puis les réglages de celui qui est choisi, et « Tap » pour un délai), avec « < 1 / 3 > » quand la table a plusieurs blocs. La page « Envois » d'une voie met les Aux sur une ligne et les effets dessous, sur deux lignes au-delà de 8. La page « Retours » d'un Aux règle ce qu'il joue de chaque effet.

Page d'un DCA : un bouton par voie, en cuivre quand elle est dans le groupe ; les 4 faders sont en bas. Page « Scènes » : les 8 mémoires (numéro et nom, « 5 - » quand elle est vide), puis Rappeler, Enregistrer et Renommer pour celle qui est choisie. Sur une mémoire vide, seul Enregistrer marche. Sur une mémoire pleine, Enregistrer devient « Remplacer ? » en rouge, jusqu'au second appui ou à un autre choix. Renommer met un champ de texte et OK à la place des boutons ; Entrée valide. Maquette : `pages_scenes.png`, dans `art/proposals/digital-mixer/`.
