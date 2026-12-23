# Grands systèmes : chaîne de diffusion et line array — design

Sous-projet « Gamme d'enceintes et amplification », tranche 3 ([SPEC](../../SPEC.md)). Suite de l'ampli ([2026-12-09-amplifier-design.md](2026-12-09-amplifier-design.md)), de la limite de puissance ([2026-12-10-amp-power-limit-design.md](2026-12-10-amp-power-limit-design.md)) et de la table de mixage ([2026-12-14-mixing-console-design.md](2026-12-14-mixing-console-design.md)).

## 1. But

Aujourd'hui, on monte un système de soirée : lecteur ou table, un ou deux amplis, des têtes et des caissons. La coupure entre têtes et caissons est figée dans chaque modèle, et un ampli n'a que deux canaux. Après cette tranche, le joueur câble un vrai système de festival :

- un **processeur de diffusion** répartit le signal en bandes, règle le gain de chaque sortie et la limite pour protéger les amplis ;
- un **répartiteur de ligne** envoie un signal vers plusieurs amplis ;
- un **ampli de festival** à 4 canaux alimente les gros modèles ;
- un **line array** (enceintes accrochées en colonne sous un bumper, ou posées sur un caisson) couvre une grande zone, chaque enceinte visant sa propre distance selon sa place dans la colonne ;
- un **caisson de festival** donne les basses.

Le **soundsystem de rave** (caissons et têtes à pavillon, empilés en mur) vient après, avec sa propre petite spec.

Critères de réussite :

- un processeur entre une table et deux amplis : les caissons ne jouent que sous 100 Hz, les têtes au-dessus, on l'entend en jeu et on le voit sur les vumètres du processeur ;
- un seuil de limiteur bien réglé garde un ampli surchargé sous 100 % : plus de saturation ni de protection ;
- une colonne de 8 enceintes suspendue à 10 blocs de haut ou plus : le son reste fort et régulier en marchant de 10 à 150 blocs face à la scène ;
- le joueur comprend son système sans lire la spec : testeur, popup « Prises », écrans avec vraies valeurs.

## 2. Décisions

| # | Question | Choix |
|---|---|---|
| G1 | Ce que la tranche ajoute | Nouveaux modèles géants (A) et chaîne de diffusion (C) ; les groupes actuels servent à les assembler |
| G2 | Familles de modèles | Line array (festival) puis soundsystem (rave), dans deux branches successives |
| G3 | Blocs de la chaîne | Processeur de diffusion, répartiteur de ligne, ampli de festival |
| G4 | Protection | Un limiteur sur chaque sortie du processeur |
| G5 | Pose du line array | Bloc par bloc : chaque enceinte est un vrai bloc, posé sous la précédente (sous un bumper) ou empilé sur un caisson |
| G6 | Courbe | Automatique : l'angle dépend seulement de la place sous le bumper ; ni écran ni réglage ; pas de calcul d'interférences |
| G7 | Ordre | Processeur, puis répartiteur et ampli de festival, puis line array (approche 1) |
| G8 | Release | La `v0.3.0` sort après la vérification en jeu de la tranche 2 ; aucune PR de cette tranche n'est fusionnée avant |
| G9 | Moteur à chaîne | Dans un second temps, dans sa propre PR (6.6) |

## 3. Processeur de diffusion

Un bloc de rack, posé et orienté comme un ampli, entre la source (table, lecteur) et les amplis.

### 3.1 Prises

- 2 entrées, A (point orange) et B (point bleu), sans trait.
- 4 sorties, 1 à 4, sans point, avec un trait **cuivre** : ce sont des sorties principales, comme celles du lecteur, de l'ampli et du Master ; pas de nouvelle couleur dans la charte des prises de `CLAUDE.md`, sur le bloc comme dans la popup.
- Un câble sur une sortie transporte le canal choisi par sa source : gauche (A), droite (B) ou mono (A+B).

### 3.2 Réglages d'une sortie

| Réglage | Valeurs | Défaut |
|---|---|---|
| Source | A, B, A+B | A pour 1 et 3, B pour 2 et 4 |
| Coupe-bas | désactivé, 20 à 500 Hz (pas logarithmiques) | désactivé |
| Coupe-haut | désactivé, 20 Hz à 20 kHz | désactivé |
| Gain | −∞ (fader en bas) à +6 dB | 0 dB |
| Mute | oui, non | non |
| Seuil du limiteur | −30 à 0 dB, ou désactivé | désactivé |

Deux préréglages remplissent une sortie en un clic : « Têtes » (coupe-bas 100 Hz, coupe-haut désactivé) et « Caissons » (source A+B, coupe-haut 100 Hz, coupe-bas désactivé). Ils ne sont pas gardés : la sortie garde seulement les valeurs.

Les filtres ont une pente de 24 dB par octave, comme les coupures des modèles.

### 3.3 Où vivent les réglages, où agit le son

- `core` : un record `ProcessorSettings` (4 `ProcessorOutput`), qui borne chaque valeur à sa construction, et ses codecs dans `component`. Les réglages vivent dans le bloc et dans son objet, comme ceux de l'ampli.
- Un paquet du client (`ProcessorSettingsPayload`) passe par le budget « curseurs » de `PacketLimits` et par la vérification de portée et de chargement, comme `AmplifierNetwork`.
- **Le son** est traité côté client, dans le rendu en bus (`MixBus`), comme les traitements de la console numérique : filtres avec le code de `EqCurve`, limiteur avec le code de `Limiter`. Le témoin du limiteur et le vumètre d'une sortie montrent la vraie réduction et le vrai niveau.
- **Les coupures figées des modèles** (`lowCutHz`, `highCutHz`) restent : elles disent ce que le haut-parleur sait jouer. Le filtre du processeur s'ajoute par-dessus.

### 3.4 La charge des amplis

La charge d'un canal d'ampli se calcule aujourd'hui sur la puissance des enceintes et le gain (`PowerLoad`), pas sur le signal. Le processeur entre dans ce calcul, en `core` :

- le gain de sortie du processeur multiplie le niveau qui arrive à l'ampli ;
- le seuil du limiteur plafonne ce niveau : niveau pris en compte = min(niveau, seuil) ;
- un mute ou une sortie sans source donne une charge nulle.

Le calcul reste fait sur événement (réglage, câble, mode, marche), jamais par tick. Un seuil bien réglé garde donc vraiment le canal sous 100 %.

### 3.5 Écran, testeur, popup

- Écran : 4 colonnes, une par sortie : source, petite courbe de filtre, gain, seuil du limiteur avec son témoin, vumètre ; boutons des préréglages ; bouton « Prises » commun. Bulles d'aide sur chaque réglage, comme l'écran de la table.
- Testeur : le processeur est un maillon du système, avec sa couleur. Une enceinte derrière une sortie coupée est muette pour la raison « Sortie du processeur coupée ».
- Popup « Prises » : l'infobulle d'une sortie donne sa bande (« 100 Hz – 20 kHz »), sa source et la charge de l'ampli derrière.

## 4. Répartiteur de ligne

- Petit bloc passif, sans écran ni réglage : 1 entrée, 4 sorties qui recopient le signal reçu, avec son canal (gauche, droite ou mono). Une paire stéréo demande deux répartiteurs.
- Prises : entrée sans trait ; sorties avec un trait **blanc**, nouvelle couleur « recopie », ajoutée à la charte.
- Dans `core.cable.signal`, c'est un maillon qui passe le signal sans le changer ; il ne change ni le son ni la charge.
- Les limites actuelles des systèmes (nombre d'enceintes, recherche de chemins bornée) s'appliquent : un répartiteur ne permet pas un système sans fin.

## 5. Ampli de festival

- Nouvelle entrée de `AmpModel` : `FESTIVAL`, 4 canaux à 2 500 W.
- Deux paires, A-B et C-D, chacune avec son mode (stéréo, parallèle, bridge). En bridge, la paire donne 5 000 W sur sa première sortie.
- 4 entrées, 4 sorties, un gain et un témoin de protection par canal, un interrupteur.
- `AmpModel` gagne un nombre de canaux ; le code de charge, de saturation et de protection passe de « deux canaux » à « les canaux du modèle ». Les deux amplis actuels gardent leur comportement exact.
- Écran : celui de l'ampli de tournée, avec 4 faders et un sélecteur de mode par paire.
- Pas de délai, pas de matrice de routage : le processeur sert à router.

## 6. Line array

Cette section remplace la première conception (multibloc tenu par le bumper, blocs invisibles, écran « Colonne »), jugée trop compliquée et peu fiable. Principe : **chaque bloc de la colonne est une enceinte comme celles d'aujourd'hui**, et réutilise leurs câbles, leur chaînage, leur charge et leurs groupes.

### 6.1 Les blocs

Les enceintes sont passives : elles ne sonnent que derrière un ampli. Chacun de ces blocs fait un bloc de large.

- **Enceinte line array** : un bloc contient **deux modules** l'un sur l'autre. Module au design **D** choisi par l'utilisateur : cadre acier de tournée, barres d'accroche apparentes, logo à gauche sur la grille ; 2 haut-parleurs de 10" et un pavillon d'aigus par module. Directivité très large à l'horizontale, très étroite à la verticale.
- **Caisson de festival** : double 18", le plus de basses du mod. Design **A** choisi par l'utilisateur : deux 18" côte à côte, évents dessus et dessous, avec les joues et les plaques d'accroche du module. Il se groupe avec les caissons de festival voisins comme les caissons actuels.
- **Bumper** : cadre d'accroche, design **A** choisi par l'utilisateur (cadre plat en acier, manille au milieu), **sans logo** et sans prise. Il se pose sous la face inférieure d'un bloc solide.
- **Grilles** : l'enceinte et le caisson ont une version avec et sans grille ; un clic accroupi l'enlève ou la remet, comme sur les enceintes actuelles. Elle porte le logo du mod. Elle s'enlève par bloc, donc pour les deux modules à la fois.

### 6.2 La colonne

- **Suspendue** : la première enceinte se pose sous un bumper, chaque suivante sous la précédente, **8 blocs au plus** (16 modules). Elle prend l'orientation du bloc qui la tient.
- **Au sol** : la première se pose sur un caisson de festival, chaque suivante sur la précédente, 8 blocs au plus. La pile est droite.
- L'enceinte ne se pose nulle part ailleurs ; une pose refusée affiche un message et garde l'objet. Si les deux poses sont possibles (une enceinte dessus, un caisson dessous), la colonne suspendue l'emporte.
- Chaque enceinte garde dans son état de bloc sa **place** : 1 à 8 sous le bumper, 0 au sol. La place est fixée à la pose et ne change plus : ajouter une enceinte en bas ne change rien au-dessus.
- **Casse** : une enceinte dont le support disparaît tombe en objet, donc tout ce qui pend dessous (ou qui est empilé dessus, au sol) tombe à la suite. C'est la règle de survie des blocs vanilla, sans liste ni parcours de la colonne. Les enceintes du côté du support restent et continuent de sonner.

### 6.3 La courbe

- L'angle de chaque enceinte est lu dans une table de `core`, une valeur par place. La pile au sol est à 0°.
- Trois tables rendues avec Blockbench, au choix de l'utilisateur (**à valider**) :

| Courbe | Angles de la place 1 à 8 | Recul du bas |
|---|---|---|
| A, légère (proposée) | 0, 1, 2, 3, 4, 6, 8, 10° | 0,6 bloc |
| B, moyenne | 0, 1, 2, 4, 6, 9, 12, 16° | 0,9 bloc |
| C, forte | 0, 1, 3, 6, 10, 15, 20, 26° | 1,4 bloc |

- **Dessin** : un modèle de bloc par place, incliné et décalé pour s'accrocher par l'avant au bloc du dessus. Pas de rendu spécial ni de donnée à synchroniser : la place suffit.
- **Hitbox** : elle suit la courbe. La forme de chaque bloc est faite de deux boîtes droites, une par module, posées au centre du module dessiné ; elle sert au contour, au clic et à la collision. Elle se calcule en `core` depuis la place, comme le dessin et les prises, donc les trois restent d'accord.
- **Limite de Minecraft** : la collision marche pour une forme qui dépasse sa case d'un bloc au plus. Le clic, lui, ne touche une forme que si le regard traverse la case du bloc. De face et de dos, tout se vise ; exactement de côté, la partie arrière qui dépasse ne se vise pas. Avec la courbe A, cela concerne les places 6 à 8 (13, 28 et 48 % de la profondeur) ; avec B, 22, 45 et 76 % ; avec C, la place 8 sort entièrement de sa case, donc C est écartée si la hitbox doit suivre.
- La case derrière la colonne reste libre : un bloc posé juste derrière le bas traverse le dessin.

### 6.4 Câbles et son

- Chaque enceinte a au dos les deux prises des enceintes actuelles (plaque acier, ligne de cuivre entre elles, on branche sur l'une ou l'autre). On câble à la main d'une sortie d'ampli vers une enceinte, puis d'enceinte en enceinte.
- Le bout d'un câble est dessiné à la prise du modèle incliné ; sa position se calcule depuis la place, dans la même classe que l'angle.
- **Charge** : 2 000 W par enceinte. Un ampli de festival en alimente 4, une par sortie ; une colonne de 8 en demande deux.
- **Son** : les enceintes voisines qui reçoivent le même signal forment un groupe, comme aujourd'hui. Dans le groupe, chaque enceinte rayonne selon son angle ; les contributions s'additionnent en puissance, sans calcul d'interférences. Le haut porte loin, le bas couvre le public proche.
- Le testeur montre l'angle de l'enceinte visée.

### 6.5 Visuels

Chaque bloc passe par 3 ou 4 propositions rendues, choisies par l'utilisateur avant d'être dessinées pour de bon. Les enceintes sont montrées avec et sans grille. Les textures suivent les règles de `CLAUDE.md` (exemples vanilla, faces par côté, dossiers par famille).

### 6.6 Plus tard : le moteur à chaîne

Hors de cette PR. Il montera et descendra la colonne **d'un bloc à la fois**, en déplaçant de vrais blocs avec leurs câbles. Design **A** choisi par l'utilisateur : moteur noir à bande jaune, pendu par son crochet, sac à chaîne sur le côté. Ses règles seront écrites au début de sa PR.

## 7. Chiffres de départ

Réglables dans le fichier des profils (`config/ravecraft/server.json5`) comme les modèles actuels ; ajustés en jeu.

| Bloc | Puissance | Portée visée | Bande |
|---|---|---|---|
| Enceinte line array (2 modules) | 2 000 W | ~200 blocs dans l'axe pour une colonne de 4 | 70 Hz – 20 kHz |
| Caisson de festival | 2 500 W | ~150 blocs | 30 – 120 Hz |
| Ampli de festival | 4 × 2 500 W, ou 2 × 5 000 W en bridge | | |

## 8. Progression et recettes

- Enceinte line array, caisson de festival, bumper et ampli de festival : palier 4. Leurs recettes demandent les composants les plus avancés du mod et un nouveau composant de palier 4, défini dans le plan.
- Processeur et répartiteur : palier 3, car ils servent aussi aux têtes actuelles.
- Recettes avec tags `c:` vérifiés à la source, objets ajoutés à `ConventionTagsTest`, traductions `en_us` et `fr_fr`, onglet créatif.

## 9. Cas limites

- Le bloc support d'un bumper disparaît : le bumper tombe en objet, puis toute la colonne ; les câbles deviennent des bouts libres, comme aujourd'hui.
- Une enceinte cassée au milieu d'une colonne : elle et celles qui pendent dessous tombent en objets, leurs câbles deviennent des bouts libres ; le reste continue de sonner s'il est encore alimenté.
- Une 9e enceinte, ou une pose sans bumper, caisson ni enceinte : refus avec un message, l'objet est gardé.
- Deux colonnes côte à côte sur le même signal : elles forment un groupe, comme les enceintes actuelles.
- Processeur sans entrée, ou sortie sans source : sorties muettes, vumètres immobiles.
- Monde existant : rien ne change sans les nouveaux blocs.
- Paquets des écrans : quotas, portée, chunk chargé, valeurs bornées à la réception.

## 10. Découpage en PR

1. `feat/system-processor` : processeur (bloc, réglages, son, charge, écran, testeur, popup), sorties en trait cuivre.
2. `feat/festival-amp` : répartiteur et ampli de festival, couleur blanche dans la charte.
3. `feat/line-array` : enceinte line array, caisson de festival, bumper, colonnes et courbe automatique.
4. Moteur à chaîne, dans sa propre PR.
5. Plus tard, avec sa propre spec : soundsystem de rave.

Chaque PR a son plan, ses tests et sa vérification en jeu. Aucune n'est fusionnée avant la `v0.3.0`.

## 11. Tests

- JUnit (`core`) : bornes de `ProcessorSettings` ; charge avec gain de sortie, limiteur et mute ; préréglages ; routage du répartiteur ; canaux et paires de l'ampli de festival (les deux amplis actuels inchangés) ; angle et décalage de chaque place, au sol et suspendue ; prises et hitbox placées sur le modèle incliné ; hitbox à moins d'un bloc de sa case ; règles de pose (bumper, caisson, 8 au plus) ; niveau d'une colonne de 8 de 10 à 150 blocs ; charge d'une sortie qui alimente plusieurs enceintes.
- GameTests : lecteur → processeur → ampli de festival → colonne ; pose sous un bumper et sur un caisson ; pose refusée, 9e enceinte comprise ; enceinte cassée au milieu ; bumper qui perd son support ; câble branché à la main puis chaîné ; câbles en bouts libres après une casse ; joueur arrêté par la partie de la hitbox qui dépasse ; prise de la place 8 visée de dos ; réglages du processeur gardés dans l'objet ; paquets hors de portée refusés.
