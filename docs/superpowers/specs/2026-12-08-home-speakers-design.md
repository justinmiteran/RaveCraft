# Enceintes de maison — conception

Sous-projet « Gamme d'enceintes et amplification », tranche 2 (amplis et puissance), branche a. Branche `feat/home-speakers`, partie de `main`.

## 1. Contexte et découpage de la tranche 2

Choix de l'utilisateur (2026-12-08) :

- Les têtes et caissons actuels (caoutchouc, moulé) deviendront des enceintes **passives** qui ne sonnent que derrière un ampli.
- Avant cela, une gamme d'enceintes **de maison actives** (ampli intégré) prend leur place pour les petits systèmes, entre l'enceinte de soirée et le matériel pro.
- La tranche 2 se fait en trois branches successives, chacune avec sa spec :
  - **a. Enceintes de maison actives** (ce document) ;
  - **b. L'ampli**, nouveau bloc entre le lecteur et les enceintes ; les têtes et caissons pro passent en passif (leur recette perd la carte d'ampli) ;
  - **c. La limite de puissance** : ce qui arrive quand un ampli alimente trop d'enceintes.
- Conséquence de b, à écrire dans les notes de version : dans un monde existant, un système de têtes et de caissons se tait tant qu'on n'ajoute pas d'ampli. Cette branche a ne change rien aux enceintes existantes.

Progression visée :

| Palier | Enceintes | Branchement |
|---|---|---|
| Nomade | portable | autonome |
| Maison / soirée | enceinte de soirée ; étagère, colonne, caisson de maison | autonome, ou reliées au lecteur |
| Club / salle / festival | têtes et caissons pro, passifs (branche b) | lecteur → ampli → enceintes |

## 2. Les trois enceintes

| | Étagère | Colonne | Caisson de maison |
|---|---|---|---|
| Id (un par bois, §5) | `ravecraft:<bois>_bookshelf_speaker` | `ravecraft:<bois>_tower_speaker` | `ravecraft:<bois>_home_sub` |
| Taille | caisse **plus petite qu'un bloc** | 1,5 bloc de haut (bloc double, §4) | caisse **plus petite qu'un bloc** |
| Pose | là où une tête pro peut se poser : sol, dessus d'un caisson, treillis, plaque du pied réglable | au sol seulement | au sol seulement, comme les caissons pro |
| Forme (contour) | la boîte englobante du modèle de son bois | celle du modèle de son bois, coupée à 16 px : bas de 0 à 16, haut au-dessus de 16, descendu d'un bloc (plafonné à 16) | la boîte englobante du modèle de son bois |
| Joue | médiums et aigus, rien sous 70 Hz | toute la bande, basses un peu faibles | basses seules, de 35 à 120 Hz |
| Fiche (`DeviceProfile`) | 40 W, 86 dB, rien sous 70 Hz | 100 W, 88 dB, basses −2 dB sous 60 Hz, toute la bande | 150 W, 86 dB, de 35 à 120 Hz |
| Portée sur l'axe (mesurée, environ) | 50 blocs | 100 blocs | 97 blocs |
| Haut-parleurs (`Cabinets`) | un petit boomer et un tweeter | deux boomers et un tweeter | un haut-parleur de 25 cm vers l'avant |

- Toutes restent sous les têtes et caissons pro (150 à 350 W, 150 à 180 blocs) et proches de l'enceinte de soirée (120 W, environ 97 blocs).
- L'étagère et le caisson de maison ne remplissent pas leur bloc, et leur forme de collision suit leur contour : la boîte englobante du modèle de chaque bois (§6).
- Rien ne se pose sur une enceinte de maison.
- Pas de diode à l'arrière. Dans l'inventaire, une icône plate de face, comme celles des enceintes de salle (`tools/textures/home_speaker_icons.py`) : la façade propre à chaque bois, avec ses pieds, son socle, son chapeau ou son caisson d'aigu, et la grille percée teinte en jeu avec le logo en cuivre (deux barres sur les colonnes, trop étroites pour trois). Toutes les colonnes font 6 px de large. En main et au sol, l'objet garde le modèle 3D.
- Sur le bloc, la grille est posée un demi-pixel devant la façade et en retrait d'un demi-pixel sur chaque bord ; sur le bambou, dont la façade est noire, elle descend de haut en bas et ne garde que le retrait à gauche et à droite ; ses tranches montent la première rangée et la première colonne de la trame, sans l'écraser. Seules les icônes ont un bord de 1 px dans le bois du coffret, avec ou sans grille. Le socle noir des colonnes a des tons proches, mouchetés comme la blackstone, sans bord éclairé. Le boîtier d'aigu de l'acacia porte un pavillon acier à bord régulier et fente centrée.
- Les valeurs se règlent dans `config/ravecraft/server.json5`, comme celles des autres enceintes, et apparaissent dans l'infobulle (détail avec Maj).

## 3. Comportement commun

Elles se comportent comme les têtes et caissons actuels :

- Le son vient **uniquement du lecteur multimédia**, par câble audio. Elles n'ont ni écran ni clé USB.
- Deux prises à l'arrière (entrée, sortie) pour la chaîne derrière un lecteur.
- Mono ou stéréo selon le lecteur ; le caisson de maison joue la somme gauche + droite en stéréo.
- Des enceintes du **même modèle** qui se touchent par une face forment un groupe (au plus 8 par côté), plus fort et qui porte plus loin. Le bois ne compte pas : une étagère en chêne et une en sapin côte à côte font un seul groupe.
- Grille amovible et teintable : l'objet `speaker_grille` existant, même geste et même recette de teinture que les têtes.
- Visibles dans le testeur de réseau avec la couleur de leur sortie.
- Directivité calculée à partir de leurs haut-parleurs.

## 4. La colonne, bloc double

- `TowerSpeakerBlock`, bloc double sur le modèle des portes : propriété de moitié (bas, haut). Un piston la fait sauter.
- La **moitié basse** porte tout : block entity, prises, son, grille. La **moitié haute** ne fait qu'un demi-bloc (la partie du contour au-dessus du bloc bas, §2) et renvoie les clics (grille, câbles, testeur) vers la moitié basse.
- Pose refusée si la place au-dessus n'est pas libre (remplaçable) ou si le bloc dessous n'est pas un sol accepté par `StackRules`.
- Casser une moitié casse l'autre ; un seul objet tombe (avec sa grille), rien en créatif. Les câbles branchés laissent des bouts libres, comme pour toute enceinte cassée.
- Le son part du centre de la caisse, à 0,25 bloc au-dessus du centre du bloc bas (`SpeakerKind.centreLift()`). La moitié haute n'a pas de matière acoustique. Le testeur de réseau l'encadre sur toute sa hauteur.
- Eau : les deux moitiés peuvent être immergées, comme les autres enceintes.

## 5. Fabrication et place dans le jeu

Chaque enceinte existe en **12 bois** : chêne, sapin, bouleau, acajou, acacia, chêne noir, palétuvier, cerisier, chêne pâle, bambou, carmin et biscornu (`oak`, `spruce`, `birch`, `jungle`, `acacia`, `dark_oak`, `mangrove`, `cherry`, `pale_oak`, `bamboo`, `crimson`, `warped`). Cela fait **36 blocs et objets**. Le bois ne change que l'apparence (§6). La fiche, le son et le comportement restent identiques d'un bois à l'autre, et **les groupes ignorent le bois** (§3).

Recettes à l'établi, sans nouveau composant. La caisse demande les **planches de son bois** (`minecraft:oak_planks` pour le chêne, etc.), pas le tag `minecraft:planks` : c'est la planche qui choisit la variante. Il n'existe pas de tag commun par essence de planche (`ConventionalItemTags`, branche 26.3), d'où l'objet vanilla. Chaque enceinte, active, contient une carte d'ampli et une prise femelle, et **une grille de haut-parleur, de n'importe quelle couleur**.

| Enceinte | Ingrédients | Donne |
|---|---|---|
| Étagère | planches du bois, grille, haut-parleur (`speaker_driver`), moteur à pavillon (`horn_driver`), carte d'ampli, prise femelle | 1 |
| Colonne | planches du bois, grille, 2 boomers (`woofer`), moteur à pavillon, carte d'ampli, prise femelle | 1 |
| Caisson de maison | planches du bois, grille, gros boomer (`large_woofer`), carte d'ampli, prise femelle | 1 |

La grille est un ingrédient, pas un résultat : l'enceinte fabriquée prend la couleur par défaut de son bois (§6), quelle que soit la grille utilisée. Une grille non teinte remise sur l'enceinte prend la couleur du bois. La grille de craft se lit comme la façade de l'enceinte, pour ces enceintes comme pour les têtes et caissons liés : les haut-parleurs dans la colonne du milieu, dans l'ordre où ils sont sur la caisse, la grille à gauche, la carte d'ampli à droite et la prise femelle en bas à droite (étagère `PhP` / `GsA` / `PPf`, colonne `PhP` / `GWA` / `PWf`, caisson `PPP` / `GzA` / `PPf`).

- Noms : le bois puis le modèle, sur le modèle des noms vanilla, par exemple « Enceinte d'étagère en chêne » / « Oak Bookshelf Speaker », « Enceinte colonne en sapin » / « Spruce Tower Speaker », « Caisson de maison en cerisier » / « Cherry Home Subwoofer ».
- Onglet créatif : après le lecteur multimédia (qui suit l'enceinte de soirée) et avant les têtes pro.
- Outil : caisses en bois, donc `mineable/axe` (les enceintes pro sont à la pioche).
- Tags communs : aucun. `ConventionalItemTags` et `ConventionalBlockTags` (fabric-convention-tags-v2 4.10.5, branche 26.3) n'ont pas de tag pour les enceintes ou le matériel audio ; les enceintes reliées actuelles n'en ont pas non plus.

## 6. Dessins (validés le 2026-12-08)

Sources de travail : `art/proposals/home-speakers/` (`designs.py`, `grilles.py`, planches `built/planche_designs_v5.png` et `built/planche_grilles_logo_haut.png`). Elles passent dans `tools/textures/` à l'implémentation.

Base commune :

- Caisse aux tons des planches du bois, avec du grain, sans contour noir. La façade reprend le même bois dans un ton plus clair, avec un cadre d'un pixel. Le dos est dans le même bois, avec une plaque de prises en acier.
- Façades de largeur paire et centrées : 8 px pour l'étagère et la colonne, 12 px pour le caisson. L'étagère et le caisson ne remplissent pas leur bloc, et la colonne monte à 1,5 bloc (tailles exactes dans `tools/textures/home_speakers.py`).
- Le contour de chaque enceinte est la boîte englobante de son modèle, bois par bois : le tableau `HomeSpeakerOutline` (`core`), que `HomeSpeakerOutlineTest` compare aux modèles écrits par `home_speakers.py`.
- Chaque bois a **ses propres haut-parleurs**, visibles quand la grille est retirée :

| Bois | Style |
|---|---|
| Chêne | classique : cônes cuivre, évent rond |
| Sapin | studio : pavillon, cônes noirs |
| Bouleau | scandinave : alu, pieds hauts |
| Acajou | coaxial : cônes papier dans un anneau de bois |
| Acacia | pavillon cuivre posé sur le dessus |
| Chêne noir | moniteur : caches dorés, chapeau sur le dessus |
| Palétuvier | cônes ronds rouges, caches sombres |
| Cerisier | rétro : façade en tissu rose |
| Chêne pâle | moderne : cônes ronds graphite à bague argent |
| Bambou | bande noire avec plusieurs petits haut-parleurs |
| Carmin | petits cœurs de braise |
| Biscornu | grille percée, trous d'un vert sombre (la teinte la plus faible de l'animation) ; sans grille et lecteur allumé, tous les trous scintillent en turquoise (texture animée, plus faible loin des haut-parleurs, non calée sur le son) |

Grille :

- La grille est pleine. Elle est tissée en damier, légèrement variée au hasard, sans motif en diagonale. Elle fait 0,5 pixel d'épaisseur et laisse visible un bord de bois d'un pixel.
- Une enceinte fabriquée sort **avec sa grille**, d'une couleur par défaut propre au bois : chêne blanc, sapin noir, bouleau gris clair, acajou vert, acacia orange, chêne noir marron, palétuvier rouge, cerisier rose, chêne pâle gris, bambou jaune, carmin violet sourd (`#6E4280`), biscornu cyan. Ce sont les couleurs de teinture vanilla, sauf le carmin : le violet de teinture y était trop vif. Retirée, une grille jamais teinte donne un `speaker_grille` non teint, comme celles des têtes ; une grille teinte garde sa teinture.
- **Logo** : l'égaliseur en cuivre réduit à **trois barres** (petite, grande, moyenne), en relief sur la grille, centré, à 2 pixels du haut de la grille.

## 7. Découpage du code

- `core` (JUnit) :
  - `SpeakerKind` : `BOOKSHELF`, `TOWER`, `HOME_SUB` ;
  - `HomeSpeakerWood` : les 12 bois, avec leur id, leur couleur de grille par défaut et leur style ; les 36 ids en sont déduits ;
  - `DeviceProfile` et `DeviceProfiles` : les trois fiches, lues et écrites dans `server.json5` ;
  - `Cabinets` : caisses et haut-parleurs ;
  - `HomeSpeakerOutline` : le contour de chaque enceinte, la boîte englobante de son modèle ;
  - `StackRules` : colonne et caisson au sol seulement (`groundOnly`, qui choisit aussi le message de refus « Cette enceinte se pose seulement au sol »), étagère là où une tête pro se pose, rien sur une enceinte de maison ;
  - `OutputChannel` : le caisson de maison est un caisson (somme en stéréo) ;
  - `SocketSpots` : place des prises de chaque modèle (moitié basse pour la colonne).
- Jeu : étagère et caisson en `LinkedSpeakerBlock` avec leur forme ; colonne en `TowerSpeakerBlock` ; les 36 variantes enregistrées dans `HomeSpeakerBlocks`, en boucle sur `HomeSpeakerWood.homeKinds()` puis les bois, chacune avec son contour `HomeSpeakerOutline` ; `ModBlocks.linkedSpeakers()` et l'onglet créatif les prennent dans `HomeSpeakerBlocks.all()` ; le groupe compare le modèle, jamais le bois.
- Assets : modèles Blockbench (`art/models`), textures générées par `tools/textures/`, datagen (modèles, blockstates, butin, recettes, tags d'outil), traductions `en_us` et `fr_fr`.

## 8. Tests

- JUnit : 36 ids uniques déduits des bois, couleur de grille par défaut de chaque bois ; fiches et portées des trois modèles ; directivité (`Cabinets`, motif calculé) ; règles de pose et de groupe ; somme gauche + droite du caisson de maison ; place des prises ; contour de chaque bois égal à la boîte englobante de son modèle ; chaque modèle a une caisse et une fiche ; lecture et écriture des réglages.
- GameTests :
  - colonne : pose, place du dessus occupée (refus), casse par le haut et par le bas, un seul objet tombé ;
  - colonne et caisson refusés sur le pied, étagère acceptée ;
  - un câble branché sur une colonne (prise de la moitié basse), aussi d'un clic accroupi sur la moitié haute ;
  - colonne refusée quand une attache de câble occupe la case du dessus ;
  - une chaîne lecteur → étagère → colonne → caisson de maison envoie le son aux trois ;
  - grille retirée puis remise ; une enceinte fraîchement posée a la grille de la couleur de son bois ;
  - une étagère en chêne et une en sapin côte à côte, câblées, forment un groupe de 2 (`mixedWoodsGroup`) ;
  - deux étagères en stéréo jouent `LEFT` et `RIGHT`, le caisson de maison `BOTH` (`stereoPair`) ;
  - chaque recette donne la variante de sa planche.
- En jeu : les trois modèles posés, leur son comparé à l'enceinte de soirée, une paire d'étagères en stéréo avec le caisson, un groupe de colonnes.

## 9. Hors sujet

L'ampli et le passage des enceintes pro en passif (branche b), la limite de puissance (branche c), une lecture autonome par clé USB, un nouveau composant.
