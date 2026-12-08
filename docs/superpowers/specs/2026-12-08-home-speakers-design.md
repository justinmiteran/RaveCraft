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
| Id | `ravecraft:bookshelf_speaker` | `ravecraft:tower_speaker` | `ravecraft:home_sub` |
| Taille | caisse **plus petite qu'un bloc** | 1,5 bloc de haut (bloc double, §4) | caisse **plus petite qu'un bloc** |
| Pose | sur n'importe quel dessus solide, ou sur le pied réglable | au sol seulement | au sol seulement, comme les caissons pro |
| Joue | médiums et aigus, rien sous 70 Hz | toute la bande, basses un peu faibles | basses seules, de 35 à 120 Hz |
| Fiche (`DeviceProfile`) | 40 W, 86 dB, rien sous 70 Hz | 100 W, 88 dB, basses −2 dB sous 60 Hz, toute la bande | 150 W, 86 dB, de 35 à 120 Hz |
| Portée sur l'axe (environ) | 60 blocs | 100 blocs | 110 blocs |
| Haut-parleurs (`Cabinets`) | un petit boomer et un tweeter | deux boomers et un tweeter | un haut-parleur de 25 cm vers l'avant |

- Toutes restent sous les têtes et caissons pro (150 à 350 W, 150 à 180 blocs) et proches de l'enceinte de soirée (120 W, environ 97 blocs).
- Les tailles exactes des caisses sont fixées par les dessins choisis (§6) ; l'étagère et le caisson de maison ne remplissent pas leur bloc, et leur forme de collision suit la caisse.
- Les valeurs se règlent dans `config/ravecraft/server.json5`, comme celles des autres enceintes, et apparaissent dans l'infobulle (détail avec Maj).

## 3. Comportement commun

Elles se comportent comme les têtes et caissons actuels :

- Le son vient **uniquement du lecteur multimédia**, par câble audio. Elles n'ont ni écran ni clé USB.
- Deux prises à l'arrière (entrée, sortie) pour la chaîne derrière un lecteur.
- Mono ou stéréo selon le lecteur ; le caisson de maison joue la somme gauche + droite en stéréo.
- Des enceintes du **même modèle** qui se touchent par une face forment un groupe (au plus 8 par côté), plus fort et qui porte plus loin.
- Grille amovible et teintable : l'objet `speaker_grille` existant, même geste et même recette de teinture que les têtes.
- Visibles dans le testeur de réseau avec la couleur de leur sortie.
- Directivité calculée à partir de leurs haut-parleurs.

## 4. La colonne, bloc double

- `TowerSpeakerBlock`, sur le modèle des portes : propriété de moitié (bas, haut).
- La **moitié basse** porte tout : block entity, prises, son, grille. La **moitié haute** ne fait qu'un demi-bloc (forme de 8 pixels de haut) et renvoie les clics (grille, câbles, testeur) vers la moitié basse.
- Pose refusée si la place au-dessus n'est pas libre (remplaçable) ou si le bloc dessous n'est pas un sol accepté par `StackRules`.
- Casser une moitié casse l'autre ; un seul objet tombe (avec sa grille), rien en créatif. Les câbles branchés laissent des bouts libres, comme pour toute enceinte cassée.
- Le son part du milieu de la colonne, à 0,75 bloc au-dessus du bas ; le testeur de réseau l'encadre sur toute sa hauteur.
- Eau : les deux moitiés peuvent être immergées, comme les autres enceintes.

## 5. Fabrication et place dans le jeu

Recettes à l'établi, sans nouveau composant. Caisse en bois : `minecraft:planks` (`ItemTags.PLANKS`, tag vanilla). Chaque enceinte, active, contient une carte d'ampli et une prise femelle.

| Enceinte | Ingrédients | Donne |
|---|---|---|
| Étagère | planches, haut-parleur (`speaker_driver`), moteur à pavillon (`horn_driver`), carte d'ampli, prise femelle | 1 |
| Colonne | planches, 2 boomers (`woofer`), moteur à pavillon, carte d'ampli, prise femelle | 1 |
| Caisson de maison | planches, gros boomer (`large_woofer`), carte d'ampli, prise femelle | 1 |

Les grilles des trois modèles proviennent de la même recette de grille que les têtes. Les formes exactes des recettes sont fixées dans le plan.

- Noms : « Enceinte d'étagère » / « Bookshelf Speaker », « Enceinte colonne » / « Tower Speaker », « Caisson de maison » / « Home Subwoofer ».
- Onglet créatif : entre l'enceinte de soirée et les têtes pro.
- Outil : caisses en bois, donc `mineable/axe` (les enceintes pro sont à la pioche).
- Tags communs : aucun. `ConventionalItemTags` et `ConventionalBlockTags` (fabric-convention-tags-v2 4.10.5, branche 26.3) n'ont pas de tag pour les enceintes ou le matériel audio ; les enceintes reliées actuelles n'en ont pas non plus.

## 6. Dessins

Pour chaque modèle, 3 ou 4 propositions rendues à côté des enceintes existantes et des blocs vanilla en bois les plus proches, avant tout code de modèle. Direction : caisse en bois de maison (tons de planches, grain), façade avec haut-parleurs visibles derrière la grille, prises à l'arrière, sans contour noir. L'étagère et le caisson de maison sont nettement plus petits qu'un bloc ; la colonne est fine et monte à 1,5 bloc.

## 7. Découpage du code

- `core` (JUnit) :
  - `SpeakerKind` : `BOOKSHELF`, `TOWER`, `HOME_SUB` ;
  - `DeviceProfile` et `DeviceProfiles` : les trois fiches, lues et écrites dans `server.json5` ;
  - `Cabinets` : caisses et haut-parleurs ;
  - `StackRules` : colonne et caisson au sol seulement, étagère sur un dessus ou sur le pied ;
  - `OutputChannel` : le caisson de maison est un caisson (somme en stéréo) ;
  - `SocketSpots` : place des prises de chaque modèle (moitié basse pour la colonne).
- Jeu : étagère et caisson en `LinkedSpeakerBlock` avec leur forme ; colonne en `TowerSpeakerBlock` ; enregistrement dans `ModBlocks.linkedSpeakers()` et l'onglet créatif.
- Assets : modèles Blockbench (`art/models`), textures générées par `tools/textures/`, datagen (modèles, blockstates, butin, recettes, tags d'outil), traductions `en_us` et `fr_fr`.

## 8. Tests

- JUnit : fiches et portées des trois modèles ; directivité (`Cabinets`, motif calculé) ; règles de pose et de groupe ; somme gauche + droite du caisson de maison ; place des prises ; lecture et écriture des réglages.
- GameTests :
  - colonne : pose, place du dessus occupée (refus), casse par le haut et par le bas, un seul objet tombé ;
  - colonne et caisson refusés sur le pied, étagère acceptée ;
  - un câble branché sur une colonne (prise de la moitié basse) ;
  - une chaîne lecteur → étagère → colonne → caisson de maison envoie le son aux trois ;
  - grille retirée puis remise.
- En jeu : les trois modèles posés, leur son comparé à l'enceinte de soirée, une paire d'étagères en stéréo avec le caisson, un groupe de colonnes.

## 9. Hors sujet

L'ampli et le passage des enceintes pro en passif (branche b), la limite de puissance (branche c), une lecture autonome par clé USB, un nouveau composant.
