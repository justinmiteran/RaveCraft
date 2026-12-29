# Moteur à chaîne

Quatrième PR de la tranche 3, empilée sur `feat/line-array`. Elle suit la section 6.6 de la [spec des grands systèmes](2026-12-22-big-systems-design.md) et n'est pas fusionnée avant la `v0.3.0`.

## 1. But

Monter et descendre une colonne de line array suspendue sans la démonter : on la câble en bas, puis on la monte à sa hauteur de concert. Le mouvement se fait **d'un bloc à la fois**, en déplaçant de vrais blocs, comme le trépied le fait déjà avec une tête.

Choix de l'utilisateur :
- dessin du moteur **C** (boîtier noir, plaque jaune, sac à chaîne sur le côté), mais **fixé en haut** comme le A : le moteur reste au plafond, la chaîne s'allonge jusqu'au bumper ;
- commande par **clic sur le moteur** et par **télécommande** ; pas de redstone ;
- pas de logo sur le moteur.

## 2. Les blocs

- **Moteur à chaîne** (`chain_hoist`) : se pose sous la face inférieure d'un bloc solide ou sous une structure (truss) du mod. Il ne bouge jamais. Un piston ne le pousse pas.
- **Chaîne du moteur** (`hoist_chain`) : un bloc fin par bloc de descente, posé et retiré par le moteur. Elle n'a pas d'objet, n'est pas dans l'onglet créatif et ne lâche rien. Elle tient sous un moteur ou sous une autre chaîne du moteur. Ce n'est pas le bloc de Minecraft : celui-ci tombe en objet (chaînes gratuites à l'infini), tient seul en l'air et se confondrait avec une chaîne posée par un joueur.
- **Bumper** : tient maintenant aussi sous un moteur, sous sa chaîne, et sous une structure du mod. Ce dernier cas lève une limite de la PR de la line array.

Aucune hauteur n'est enregistrée : elle se lit en comptant les chaînes sous le moteur, 16 au plus, et seulement quand on le commande. Rien ne tourne à chaque tick.

**Casse :** c'est la règle de survie des blocs, comme pour la colonne. Le moteur, son support ou une chaîne disparaît : ce qui pend dessous tombe à la suite, le bumper et les enceintes en objets, leurs câbles en bouts libres.

## 3. Le mouvement

La descente va de 0 (bumper juste sous le moteur) à **16 blocs**. Un pas déplace ensemble le bumper et ses 8 enceintes au plus. Chaque enceinte garde sa place dans la colonne, sa couleur, sa grille, ses réglages et ses câbles.

Un pas est refusé, sans rien changer, avec un message au-dessus de la barre d'objets :

| Cas | Message |
|---|---|
| Rien n'est accroché au moteur | Rien n'est accroché au moteur |
| Déjà en haut | La colonne est tout en haut |
| 16 blocs de chaîne sortis | La chaîne est au bout |
| Un bloc, un joueur, une créature ou une attache de câble est dans une case à occuper | Quelque chose gêne la colonne |
| Une attache de câble est fixée sur un bloc de la colonne | Une attache de câble tient à la colonne |
| Un câble dépasserait la limite du serveur | Un câble est trop court |

**Câbles :** la limite (12 blocs par défaut) se mesure entre deux points d'accroche, et chaque attache la fait repartir à zéro. Un câble dont les deux bouts bougent ensemble garde sa longueur, il n'est donc pas vérifié. Un câble déjà trop long peut toujours raccourcir. Un pas ne débranche et ne casse jamais un câble. Un câble en cours de pose suit l'enceinte d'où il part.

La vérification porte sur toute la colonne d'un coup, avant tout changement : case par case, chaque enceinte trouverait sa voisine sur son chemin.

## 4. Les commandes

**Clic sur le moteur**, à main vide : monte d'un bloc ; accroupi : descend d'un bloc. Mêmes gestes que le trépied.

**Télécommande** (`hoist_remote`), un objet :
- clic sur un moteur : le relie, ou l'enlève s'il l'était déjà ; un message donne le nombre de moteurs reliés, **8 au plus** ;
- clic ailleurs : monte d'un bloc tous les moteurs reliés ; accroupi : les descend ;
- portée de **64 blocs** autour du joueur, dans la même dimension ;
- **tous ou aucun** : si un moteur relié refuse, aucun ne bouge et le message donne la raison. Deux colonnes parties à la même hauteur y restent ;
- un moteur hors de portée, dans un chunk non chargé ou dans une autre dimension fait refuser le pas ; un moteur cassé à portée est retiré en premier, avec un message, et rien ne bouge à ce clic ;
- une demi-seconde entre deux clics pour relier ; pour déplacer, voir la section 9 ;
- les moteurs reliés sont gardés dans l'objet, et l'infobulle en donne le nombre.

Les deux commandes respectent les droits de construction du joueur à l'endroit du moteur (mode aventure, protection du spawn). En mode aventure, la télécommande ne relie pas non plus de moteur. Tout est décidé par le serveur, avec les clics ordinaires de Minecraft : aucun nouveau paquet réseau.

## 5. Le code

- `core/speaker/HoistRules` : profondeur, limites et raison du refus, en Java pur.
- `core/cable/graph/DeviceMoves` : vérifier et déplacer **un ensemble** d'appareils. Les règles d'un seul appareil restent celles d'aujourd'hui.
- Le déplacement d'une enceinte avec ses données existe dans `block/TripodLift` : il en sort pour servir aux deux.
- `block/HoistLift` : lit la colonne, demande la règle, applique le pas. Il prend une liste de moteurs, ce qui donne le « tous ou aucun » de la télécommande.
- Aucune entité de bloc, aucune sauvegarde et aucune entrée `LAYERS` nouvelles.

## 6. Visuels et recettes

- Moteur : dessin validé (`hoist_top.png`), retexturé dans le style du mod, avec une icône d'inventaire à plat si le modèle y rend mal.
- Chaîne : l'aspect de la chaîne de Minecraft, choisi par l'utilisateur. Le modèle du mod renvoie à celui du jeu, sans copier sa texture, donc il suit le pack de textures du joueur. Le bout de chaîne sous le moteur et celui du bumper ont le même aspect, et les maillons se suivent du moteur au bumper.
- Télécommande : 3 ou 4 propositions d'icône, choisies par l'utilisateur avant d'être dessinées.
- Recettes de palier 4 pour le moteur (fer, aimant en néodyme, redstone, chaînes par `c:chains`) et simple pour la télécommande (boîtier en plastique, redstone, bouton). Tags vérifiés à la source, aucun conflit avec une recette du mod.
- Traductions `en_us` et `fr_fr`, onglet créatif, butin, tags d'outil, `docs/SPEC.md`.

## 7. Tests

- JUnit : chaque refus de `HoistRules` et ses bornes (0 et 16) ; déplacement d'un ensemble d'appareils : câbles internes gardés, câble externe trop long refusé, câble déjà trop long qui raccourcit, colonne pleine qui ne se gêne pas elle-même.
- GameTests : descente puis montée d'une colonne de 8, avec place, couleur, grille et câbles gardés ; sol, joueur et attache qui bloquent ; câble trop court ; haut et bout de chaîne ; chaîne cassée et moteur cassé, sans chaîne orpheline ni objet dupliqué ; pose du moteur et du bumper sous une structure ; télécommande : relier, enlever, 9e moteur, tous ou aucun, moteur cassé, hors de portée ; joueur sans droit de construction ; colonne toujours alimentée après un pas.

## 8. Laissé de côté

- Redstone et écran de réglage.
- Bruit du moteur : à proposer après l'essai en jeu.
- Moteur pour autre chose qu'une colonne de line array.

## 9. Mouvement animé (ajouté le 2026-12-29, PR `feat/lift-animation`)

Demandé par l'utilisateur pour le moteur **et** le trépied : 0,5 seconde par bloc.

- **Seulement à l'écran.** Le serveur déplace les blocs d'un coup, comme avant ; la hitbox et le son arrivent donc avant l'image. Rien n'est enregistré.
- Le serveur annonce chaque pas aux joueurs qui voient les blocs (`LiftNotice`, envoyé par `LiftPayload`). Le client cache ces blocs dans le terrain (`HiddenCells`, par l'API de modèles de Fabric, sans mixin) et les dessine en mouvement (`GlideRenderer`), comme le jeu le fait pour un piston, avec la couleur des grilles.
- Moteur : la chaîne sort du moteur ou y rentre. Trépied : le plateau et son mât coulissent dans la partie du dessous. Le mât ne descend jamais sous cette partie, et la bague en cuivre reste fixe au joint (`GlidingBlock`). Les câbles branchés suivent.
- **Clic maintenu** : un pas tous les 8 ticks, à la main comme à la télécommande ; les clics plus rapprochés sont ignorés. Un pas qui commence avant la fin du précédent repart de la position affichée, ce qui donne un mouvement continu.
- Les blocs restent dessinés 5 ticks à l'arrivée, le temps que le terrain les montre de nouveau : pas de clignotement.
- Tests : `GlideTest` (positions, enchaînement, chaîne dans le moteur) et `LiftGlideGameTest` (pièces annoncées, paquet, rythme des clics).
