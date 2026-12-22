# Écran de la console numérique : grand écran, molettes et repli — design

Refonte de la fenêtre de la console numérique décrite au §9 de [2026-12-14-mixing-console-design.md](2026-12-14-mixing-console-design.md). Seul l'écran change.

## 1. But

La fenêtre actuelle a de petites courbes, des molettes sans valeur écrite et des boutons empilés à gauche. La nouvelle ressemble à une vraie console : un grand écran, une rangée de molettes dessous avec leurs valeurs, puis les faders. L'écran se replie pour donner toute la hauteur aux faders.

Critères de réussite :

- **aucune fonction ne disparaît** (liste au §7) ;
- la valeur de chaque molette se lit sans infobulle ;
- 11 tranches visibles au lieu de 7 ;
- écran replié, un fader de voie fait 171 px (63 px ouvert, 80 px aujourd'hui) ;
- tout tient avec la plus grande table, 8 blocs : 15 voies, 8 Aux, 8 Matrices, 16 effets.

## 2. Décisions

| # | Question | Choix |
|---|---|---|
| E1 | Disposition | Proposition C : grand écran, molettes **sous** l'écran, tranches en bas |
| E2 | Faders | Un **repli** de l'écran. Les molettes à droite de l'écran (faders de 101 px) ont été dessinées, puis écartées |
| E3 | EQ | Une bande à la fois, choisie par une molette ou par un clic sur la courbe |
| E4 | Envois, Retours, Sources | Tous les niveaux en barres ; les molettes règlent un groupe de 6 |
| E5 | Effets | Une **tranche par effet**, choisie comme une voie ; son fader est le retour. Écartés : une rangée d'onglets E1 à E16, des molettes Effet et Genre, un mur de petits écrans, des flèches |

Non retenus, faute de besoin : tirer un point de l'EQ ou une barre à la souris, retenir le repli après la fermeture de la fenêtre.

Maquettes : `art/proposals/digital-mixer-redesign/C-1-voies.png` à `C-6-repli.png` (écrans C1 à C29), et `C-choix-effet.png` pour les effets, refaites par `pages_c.py` et `fx_choice.py`. Ce dossier est local, hors de git.

## 3. La fenêtre

440 × 262 px (360 × 255 aujourd'hui). De haut en bas, en pixels depuis le coin de la fenêtre :

| Zone | Ouvert | Replié |
|---|---|---|
| Titre, 5 couches (Voies, Bus, DCA, Effets, Scènes), bouton « Prises » | y 3 à 18 | pareil |
| Écran | y 20, haut de 88 | y 20, haut de 18 |
| Molettes | y 110, haut de 36 | absentes |
| Tranches et Master | y 148, haut de 107 | y 40, haut de 215 |
| Barre de défilement, s'il y a plus de 11 tranches | y 252 ; les tranches perdent 5 px de haut | pareil |

- DCA et Scènes n'ont pas de molettes : leur écran prend aussi cette place (126 px de haut).
- Le titre est coupé avant les boutons des couches s'il est trop long.
- L'échelle d'interface baisse si la fenêtre ne tient pas, comme aujourd'hui (`ScreenScale`). Conséquence : une fenêtre de jeu dont l'interface fait entre 255 et 261 px de haut, ou entre 360 et 439 px de large, passe un cran en dessous.

### L'écran

- En haut à gauche, le nom de la tranche choisie dans la couleur de son rôle, puis les onglets de ses pages.
- En haut à droite, la flèche du repli, toujours au même endroit.
- Dessous, la courbe, les barres ou les boutons de la page.

### Les molettes

Une rangée de 6 places. Chaque place a une molette et une petite vitre : le nom du réglage, puis sa valeur. L'interrupteur de la page prend la place suivante. Les infobulles restent.

### Les tranches

Comme aujourd'hui, avec 11 tranches visibles. Appuyer sur une tranche la choisit ; la tranche choisie est encadrée. Quand le Master est choisi, aucune couche n'est allumée.

| Couche | Tranches |
|---|---|
| Voies, Scènes | Les voies |
| Bus | Les Aux, puis les Matrices |
| DCA | Les 4 DCA |
| Effets | Les effets de la table |

La tranche d'un effet porte son numéro en violet (« Eff 1 », puis « Ef 10 » pour tenir dans la largeur), son genre dessous (« Rév. » ou « Délai »), le fader de son retour et sa valeur. Elle n'a pas de vumètre : la console ne mesure pas le niveau d'un effet.

## 4. Les pages

| Tranche | Page | Écran | Molettes et interrupteur |
|---|---|---|---|
| Voie | Entrée | Courbe du coupe-bas | Gain, Coupe, Balance ; Coupe-bas |
| Voie | Gate | Courbe ; « Ouvert » ou « Fermé » si la porte est en marche | Seuil, Profondeur ; Gate |
| Voie | Comp | Courbe ; réduction en barre et en dB | Seuil, Ratio, Attaque, Relâche, Gain ; Comp. |
| Voie, Aux, Master | EQ | Courbe et points 1 à 4 | Bande, Freq, Gain, Q ; Plateau |
| Aux, Master | Limiteur | Courbe ; réduction en barre et en dB | Seuil, Relâche ; Limiteur |
| Voie | Envois | Une barre par Aux, puis par effet | Le groupe de 6 encadré |
| Aux | Retours | Une barre par effet | Le groupe de 6 encadré |
| Matrice | Sources | Une barre pour le Master, puis par Aux | Le groupe de 6 encadré |
| DCA | Voies du groupe | Un bouton par voie, « Oui » ou « Non » | — |
| Effet, en réverbération | — | La traîne | Type |
| Effet, en délai | — | Les échos | Temps, Répétitions ; Tap |

**EQ.** La courbe de l'EQ d'une voie montre aussi son coupe-bas, comme aujourd'hui. La molette Bande va de 1 à 4 ; un clic sur un point fait la même chose. Le point de la bande choisie est encadré. « Plateau » est grisé pour les bandes 2 et 3, qui n'en ont pas. La bande choisie est la même pour toutes les tranches tant que la fenêtre est ouverte.

**Barres.** Les niveaux sont rangés par groupes fixes de 6 ; le dernier peut être plus petit. Un clic sur une barre, ou la molette de la souris au-dessus de l'écran, passe à un autre groupe. Chaque page retient le sien tant que la fenêtre est ouverte ; si la table perd des blocs, on revient au dernier groupe qui existe. Au-delà de 18 barres, elles se resserrent et leur étiquette n'est que le numéro : la couleur dit si c'est un Aux (vert) ou un effet (violet).

**Effets.** À la place des onglets de pages, « Réverb » et « Délai » donnent son genre à l'effet choisi ; appuyer sur le genre qu'il a déjà ne change rien. Type a 3 crans : Salle, Hall, Plaque. Le retour se règle au fader de la tranche. Choisir un autre effet remet le Tap à zéro, comme aujourd'hui quand on change de paire. L'effet choisi suit son bloc quand la table change, comme une voie.

L'écran d'un effet montre son vrai comportement, sur une durée fixe :
- **délai**, sur 2 s : le son en blanc, puis un trait par écho. Le premier écho revient entier, chacun des suivants garde la part « Répétitions », comme dans `DelayLine` ;
- **réverbération**, sur 1 s : le son en blanc, puis la traîne, qui part après le pré-délai et décroît comme les peignes de `MixerReverb` pour ce type. L'étouffement des aigus n'est pas dessiné.

**Scènes.** Les 8 mémoires (numéro et nom, ou « Vide »), puis Rappeler, Enregistrer et Renommer. Les règles ne changent pas : seul Enregistrer marche sur une mémoire vide, « Remplacer ? » en rouge sur une mémoire pleine, champ de texte et OK pour renommer.

## 5. Le repli

- La flèche replie l'écran sur une ligne ; un second clic le rouvre.
- Replié, la ligne garde le nom et les onglets de la tranche. Aucun onglet n'est allumé.
- Cliquer sur un onglet rouvre l'écran sur cette page.
- Pour un effet, « Réverb » et « Délai » sont des réglages et non des pages : replié, son genre n'est qu'un texte. Un clic ne peut donc pas changer le son par erreur ; seule la flèche rouvre l'écran.
- Choisir une tranche ou une autre couche ne rouvre pas l'écran.
- Scènes n'a pas de flèche et s'affiche toujours ouverte. En la quittant, on retrouve l'état d'avant.
- La fenêtre s'ouvre toujours avec l'écran déplié.

## 6. Le code

Aucun changement côté serveur : ni réglage, ni sauvegarde, ni paquet réseau. La table analogique garde son écran.

Dans `core`, en Java pur et testé :

| Classe | Rôle |
|---|---|
| `LevelGroups` (nouvelle) | Groupes de 6 : combien, lequel contient un niveau, lequel reste après un changement de taille |
| `EffectTail` (nouvelle) | Hauteurs à dessiner : les échos d'un délai, la traîne d'une réverbération |
| `TableStrip` | Un genre de tranche de plus, l'effet |
| `BandPick` (nouvelle) | Le point de l'EQ sous un clic |
| `MixerReverb` | Ouvre son caractère à `EffectTail`, son voisin de package : le son et le dessin lisent les mêmes valeurs |

Dans `client/screen` :

| Classe | Changement |
|---|---|
| `DigitalLayout` | Nouvelles mesures ; donne la place des tranches selon ouvert, replié et défilement |
| `DigitalScreen` | Couches en haut, onglets dans l'écran, flèche, 11 tranches |
| `StripSelection` | Retient aussi le repli |
| `WheelRow` (nouvelle) | La rangée de 6 places, avec la vitre et la valeur ; `PageKnobs` ne garde que la définition des réglages |
| `PageView` (nouvelle) | Ce que les pages retiennent : bande d'EQ, groupes de barres, Tap |
| `ScreenHead`, `TextTab`, `FoldArrow`, `ScreenTile` (nouvelles) | Le haut de l'écran, ses onglets, la flèche, les cases des DCA et des scènes |
| `LevelBars` (nouvelle) | Le contrôle des barres, commun à Envois, Retours et Sources |
| `EqPage` | Une bande à la fois, points cliquables |
| `EffectPage` (remplace `EffectsPage`) | La page d'un effet, comme celle d'une autre tranche |
| `EffectsView` | Supprimée ; `PageView` garde le Tap de l'effet choisi |
| `BusStrip`, `MixerTable`, `MixerText` | La tranche d'un effet : fader, bloc, nom et couleur |
| `ReductionPane` | Barre horizontale et valeur |
| Autres pages | Mêmes réglages, nouvelle disposition |
| `EffectRow` | Supprimée |

Les pages relisent la table à chaque image, comme aujourd'hui : un réglage changé par un autre joueur se voit tout de suite.

Textes : les nouveaux libellés (valeurs courtes, Bande, Oui et Non, Vide, Rév., replier et déplier) vont dans `en_us.json` et `fr_fr.json`. Les clés qui ne servent plus sont retirées.

## 7. Rien ne disparaît

| Aujourd'hui | Demain |
|---|---|
| Boutons des pages et des couches, à gauche | Onglets dans l'écran, couches en haut |
| 12 molettes d'EQ, 2 plateaux | Molette Bande, puis Freq, Gain, Q et Plateau |
| Une molette par envoi, retour ou source | Barres, et molettes par groupe de 6 |
| Deux effets et « < 1 / 3 > » | Une tranche par effet |
| Molette du retour d'un effet | Fader de sa tranche |
| Curseur à 3 crans de la réverbération | Molette Type à 3 crans |
| Tap | Pareil |
| Tranches : fader, M, P, Pre/Post, vumètres, voyant | Pareil |
| DCA : voies du groupe et faders | Pareil |
| 8 scènes : rappeler, enregistrer, remplacer, renommer | Pareil |
| Infobulles, « Prises », défilement, échelle automatique | Pareil |

Ce qu'on perd en confort : régler deux bandes d'EQ ou deux effets demande un clic de plus entre les deux. Les voies ne se voient plus sous la page des effets : elles sont à un clic, sur Voies.

## 8. Tests

- **JUnit** :
  - `TableStrip` : un effet suit son bloc quand la table change ;
  - `LevelGroups` : 1, 6, 7 et 24 niveaux, groupe d'un niveau, table qui rétrécit ;
  - `EffectTail` : premier écho entier, part gardée ensuite, 0 et 90 % de répétitions, 20 ms et 2 s ; pré-délai et décroissance de chaque réverbération ;
  - `MixerReverbTest` inchangé et vert : le son de la réverbération ne bouge pas.
- **`./gradlew build codeQuality`** verts.
- **En jeu**, par l'utilisateur, l'écran n'ayant pas de test automatique : chaque page, le repli, une table de 1 bloc et une de 8 blocs, un bloc posé et cassé pendant que la fenêtre est ouverte, et une petite fenêtre de jeu.

## 9. Livraison

Une branche, `feat/digital-mixer-screen`, qui part de `refactor/world-dependencies`, et une pull request. Le paragraphe « Écran de la console numérique choisi » de la spec de la table de mixage renverra ici.
