# Soundsystem de rave

Cinquième PR de la tranche 3, empilée sur `feat/chain-hoist`. Elle suit la section 10 de la [spec des grands systèmes](2026-12-22-big-systems-design.md) et n'est pas fusionnée avant la `v0.3.0`.

## 1. But

Construire un mur de son de free party : des caissons de bois peints en noir, usés, empilés jusqu'à la hauteur voulue. Trois sortes d'enceintes se partagent le son : basses, médiums, aigus.

Critères de réussite :
- un mur de 2 blocs de large (2 basses, 2 médiums, 1 aigus) se câble avec un seul ampli de festival et sonne équilibré, même sans processeur ;
- près du mur, les basses tapent plus fort que deux caissons de festival, qui prennent la même place ; les médiums et les aigus portent moins loin que le line array ;
- chacun peint son mur de sa couleur.

## 2. Décisions

| # | Question | Choix de l'utilisateur |
|---|---|---|
| R1 | Esprit | Free party : bois peint en noir, usé, coins en métal |
| R2 | Enceintes | Trois : basses, médiums, aigus |
| R3 | Dessin | Basses et aigus du mur **F**, médiums du mur **H** |
| R4 | Intérieur | Peint aussi, usure légère, **teintable** ; noir par défaut |
| R5 | Bois | Un seul dessin, quel que soit le bois de la recette |
| R6 | Pose des aigus | Une seule rangée, en bas de son bloc |
| R7 | Puissance | Plus de basses et moins de portée que le festival |

Pas de multibloc : le mur prend la forme que le joueur lui donne, et chaque enceinte se branche à la main.

## 3. Les enceintes

Ce sont des enceintes passives comme les têtes et les caissons actuels (`LinkedSpeakerBlock`) : elles ne sonnent que derrière un ampli, et réutilisent leurs câbles, leur chaînage, leur charge, leur LED et leur grille.

| Bloc | Identifiant | Taille (l x h) | Façade |
|---|---|---|---|
| Caisson de rave | `rave_sub` | 2 x 1 | un gros haut-parleur entre deux bouches |
| Médium de rave | `rave_mid` | 1 x 1 | deux fentes l'une sur l'autre |
| Aigus de rave | `rave_high` | 2 x ½ | un pavillon entre quatre petits haut-parleurs ronds |

### 3.1 Les enceintes de deux blocs de large

Le caisson et les aigus occupent deux blocs côte à côte, construits comme un lit :

- **une moitié principale** porte le modèle entier, la block entity, les prises et le son ; l'autre ne fait que remplir la place et renvoie chaque clic à la principale, comme le haut de l'enceinte colonne ;
- **pose** : le bloc visé, puis celui à sa droite vu par le joueur ; si la droite est prise, celui à sa gauche. Si aucun des deux n'est libre, la pose est refusée et l'objet gardé ;
- **casse** : une moitié cassée enlève l'autre ; un seul objet tombe, et rien en créatif ;
- le clic molette, l'eau, le testeur et l'occlusion du son traitent les deux moitiés comme une seule enceinte.

### 3.2 L'empilement

| Enceinte | Se pose sur |
|---|---|
| Caisson de rave | le sol, un caisson du mod |
| Médium, aigus | le sol, un caisson ou une tête du mod (pas une enceinte line array) |

Les enceintes de maison ne portent rien, comme aujourd'hui.

- Une enceinte de deux blocs a besoin d'un appui valable **sous ses deux moitiés**. Un décalage d'un bloc, comme des briques, est donc permis.
- Rien ne se pose sur les aigus.
- Trop lourdes pour lui, les enceintes de rave ne vont ni sur un trépied ni sur une structure. Une enceinte line array ne se pose pas sur un caisson de rave.
- Une enceinte qui perd son appui, même sous une seule moitié, tombe en objet, et ce qu'elle portait tombe à la suite.

## 4. L'aspect

- **Extérieur** : contreplaqué peint en noir, éclats de bois sur les bords, coins en acier, poignées sur les côtés. Il ne se teint pas.
- **Intérieur** (bouches, fentes, pavillon) : même peinture, usure légère, dans la couleur de l'enceinte.
- **Grille** : comme sur toutes les enceintes, avec le logo du mod ; un clic accroupi à main vide l'enlève, un clic avec une grille la remet.
- **Arrière** : charte des enceintes (plaque acier, ligne de cuivre entre les deux prises, LED). Sur les enceintes de deux blocs, la plaque est au milieu. Choix de l’utilisateur : arrière simple (peinture noire usée et coins acier, rien d’autre), icônes à plat et agrandies pour remplir la case (caisson 16x10, médium 14x14, aigus 16x7), plutôt qu’à l’échelle.

### 4.1 La couleur

Une seule couleur par enceinte, pour l'intérieur et pour la grille :

- l'enceinte se teint sur l'établi comme aujourd'hui, **avec ou sans grille** ;
- enlever la grille donne une grille de cette couleur, et l'enceinte **garde** la sienne ;
- remettre une grille teinte donne sa couleur à toute l'enceinte ; une grille non teinte ne change rien ;
- la couleur reste quand on casse l'enceinte ou qu'on la copie en créatif ;
- une enceinte teinte peut changer de couleur, mais ne redevient pas non teinte.

Pour les autres enceintes, rien ne change : leur couleur part avec leur grille.

Les textures intérieures sont dessinées en gris clair et teintées par le jeu, comme la grille. Seule différence, sans teinture : l'intérieur prend un noir à lui (`0x393735`, éclairci en `0x514E4C` sur l'icône d'inventaire pour que sa forme se voie) et la grille garde son gris habituel (`0x57575B`), car on ne voit jamais les deux à la fois. Les éclats de bois sont une deuxième couche non teintée, comme l'herbe sur le côté du bloc d'herbe de Minecraft ; ils gardent donc la même couleur avec tous les colorants.

## 5. Le son

| Enceinte | Puissance | Sensibilité | Niveau à 1 m | Portée seule | Bande |
|---|---|---|---|---|---|
| Caisson de rave | 2 500 W | 85 dB | 119 dB | 256 blocs (limite du serveur) | 35 – 120 Hz |
| Médium de rave | 600 W | 83 dB | 111 dB | ~140 blocs | 120 Hz – 2,5 kHz |
| Aigus de rave | 300 W | 89 dB | 114 dB | ~195 blocs | 2,5 – 20 kHz |

Repères : deux caissons de festival, 5 000 W pour la même largeur, font 117,5 dB ; une enceinte line array fait 116 dB et porte à 250 blocs. Deux médiums ensemble font 114 dB, comme les aigus posés dessus. Ces chiffres sont réglables dans `server.json5`, comme les autres, et seront ajustés en jeu.

- **Bandes figées** : elles se suivent sans trou, donc le mur marche sans processeur. Le processeur sert à doser chaque bande et à limiter.
- **Charge** : un mur de 2 blocs de large demande 6 500 W. Un ampli de festival suffit : un caisson par sortie sur la paire A-B (en mode parallèle, elle prend une seule entrée), les deux médiums sur C, les aigus sur D.
- **Processeur** : trois sorties suffisent en mono (basses, médiums, aigus), chacune réglée sur « mono G+D ». En stéréo, il en faut deux.
- **Directivité** : basses dans toutes les directions, médiums larges, aigus plus serrés. Elle se calcule depuis la place des haut-parleurs dans le caisson (`Cabinets`), comme pour les autres modèles.
- **Groupes** : les enceintes voisines de même sorte et de même signal forment un groupe, comme aujourd'hui. Le calcul regarde maintenant toutes les cases d'une enceinte, pas seulement sa principale : deux caissons côte à côte, ou décalés comme des briques, se touchent donc bien. Un groupe reste limité à 8 blocs de côté, et deux enceintes larges tournées dans des sens différents ne se groupent pas.
- Le son part du centre de l'enceinte : entre les deux moitiés pour les larges, plus bas que le centre du bloc pour les aigus.

## 6. Recettes

Palier 4, sur l'établi. Chaque grille se lit comme la façade.

| Enceinte | Grille | Ingrédients |
|---|---|---|
| Caisson | `PDP` / `NzN` / `GAf` | N aimant de néodyme, z grand haut-parleur de grave |
| Médium | `PDP` / `WPW` / `GAf` | W haut-parleur de grave |
| Aigus | `PDP` / `hLh` / `GAf` | h moteur d'aigus, L grand moteur d'aigus |

Communs : P planches, D colorant noir, G grille, A filtre passif, f connecteur femelle.

- Planches : `minecraft:planks` (`ItemTags.PLANKS`), n'importe quel bois. Fabric API n'a pas de tag commun pour les planches.
- Colorant noir : `c:dyes/black` (`ConventionalItemTags.BLACK_DYES`, Fabric API).

## 7. Le code

- `core/speaker` : trois entrées de `SpeakerKind`, leur largeur et le centre de leur caisson ; règles d'appui dans `StackRules`.
- `core/acoustics` : trois profils et trois caissons (`Cabinets`) ; `SpeakerGroups` groupe par cases occupées, ce qui demande l'orientation dans `SpeakerPlace`.
- `core/cable/device/SocketSpots` : la place des prises.
- `block` : une classe pour les enceintes de deux blocs de large, sur le modèle de `TowerSpeakerBlock`. `world` : l'interface qui donne la moitié principale. Elle remplace les appels directs à `TallSpeaker` là où les deux cas se traitent pareil.
- `tools/textures` : un module pour la famille, avec ses sources Blockbench. Les propositions restent hors du dépôt.
- Aucun nouveau paquet réseau, aucun écran, aucun calcul par tick, aucune nouvelle entrée dans `LAYERS`.

## 8. Cas limites

- Place pour une seule moitié, limite de hauteur du monde, zone protégée ou créature sur l'une des deux cases : pose refusée, rien n'est posé.
- Un piston casse ces enceintes comme il casse l'enceinte colonne : un seul objet tombe.
- Explosion ou commande qui enlève une seule moitié : l'autre part aussi, sans donner deux objets.
- Les deux moitiés dans deux chunks différents, dont un non chargé : la moitié de remplissage ne se casse pas d'elle-même tant que l'autre n'est pas chargée.
- Une structure copiée puis tournée garde les deux moitiés, et tous les appareils orientés du mod tournent avec elle ; les câbles ne sont pas copiés. Une structure en miroir n'est pas prise en charge et peut perdre les enceintes de deux blocs de large.
- Le son des autres enceintes traverse la moitié de remplissage, comme le haut de l'enceinte colonne ; seule la moitié principale lui fait obstacle.
- Monde existant : rien ne change sans les nouveaux blocs, et les groupes des enceintes actuelles restent les mêmes.

## 9. Tests

- JUnit (`core`) : profils et bandes qui se suivent ; niveau du mur face au festival et au line array ; charge d'un mur sur un ampli de festival ; règles d'appui ; groupes d'enceintes larges côte à côte, décalées et dans les quatre orientations ; groupes actuels inchangés ; centre du son ; prises.
- GameTests : pose à droite, à gauche et refusée ; appui sous une seule moitié ; casse par chaque moitié, en survie et en créatif, un seul objet ; chute en chaîne ; clic et câble sur chaque moitié ; couleur gardée sans grille, à la casse et avec une grille d'une autre couleur ; couleur des autres enceintes inchangée ; lecteur → processeur → ampli de festival → mur.
- Rendus Blockbench de face, de dos, de côté et empilés, avec et sans grille, puis vérification en jeu par l'utilisateur.

## 10. Hors de cette PR

Enceintes sur mesure, autres tailles, logos ou dessins peints sur la façade, mur en un seul bloc.
