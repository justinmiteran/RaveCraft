# Grands systèmes : chaîne de diffusion et line array — design

Sous-projet « Gamme d'enceintes et amplification », tranche 3 ([SPEC](../../SPEC.md)). Suite de l'ampli ([2026-12-09-amplifier-design.md](2026-12-09-amplifier-design.md)), de la limite de puissance ([2026-12-10-amp-power-limit-design.md](2026-12-10-amp-power-limit-design.md)) et de la table de mixage ([2026-12-14-mixing-console-design.md](2026-12-14-mixing-console-design.md)).

## 1. But

Aujourd'hui, on monte un système de soirée : lecteur ou table, un ou deux amplis, des têtes et des caissons. La coupure entre têtes et caissons est figée dans chaque modèle, et un ampli n'a que deux canaux. Après cette tranche, le joueur câble un vrai système de festival :

- un **processeur de diffusion** répartit le signal en bandes, règle le gain de chaque sortie et la limite pour protéger les amplis ;
- un **répartiteur de ligne** envoie un signal vers plusieurs amplis ;
- un **ampli de festival** à 4 canaux alimente les gros modèles ;
- un **line array** (modules accrochés en colonne sous un bumper, ou posés sur un caisson) couvre une grande zone, chaque module visant sa propre distance selon son angle ;
- un **caisson de festival** donne les basses.

Le **soundsystem de rave** (caissons et têtes à pavillon, empilés en mur) vient après, avec sa propre petite spec.

Critères de réussite :

- un processeur entre une table et deux amplis : les caissons ne jouent que sous 100 Hz, les têtes au-dessus, on l'entend en jeu et on le voit sur les vumètres du processeur ;
- un seuil de limiteur bien réglé garde un ampli surchargé sous 100 % : plus de saturation ni de protection ;
- une colonne de 8 modules en courbe (angles qui s'ouvrent vers le bas) : le son reste fort et régulier en marchant de 10 à 150 blocs face à la scène ; la même colonne droite (tous les angles à 0°) porte plus loin mais le devant est plus faible ;
- le joueur comprend son système sans lire la spec : testeur, popup « Prises », écrans avec vraies valeurs.

## 2. Décisions

| # | Question | Choix |
|---|---|---|
| G1 | Ce que la tranche ajoute | Nouveaux modèles géants (A) et chaîne de diffusion (C) ; les groupes actuels servent à les assembler |
| G2 | Familles de modèles | Line array (festival) puis soundsystem (rave), dans deux branches successives |
| G3 | Blocs de la chaîne | Processeur de diffusion, répartiteur de ligne, ampli de festival |
| G4 | Protection | Un limiteur sur chaque sortie du processeur |
| G5 | Pose du line array | Suspendu sous un bumper avec un angle par module, ou posé au sol sur un caisson (D) |
| G6 | Effet de l'angle | Par module (B) : chaque module vise sa zone ; les modules câblés sur le même signal forment une source ; pas de calcul d'interférences |
| G7 | Ordre | Processeur, puis répartiteur et ampli de festival, puis line array (approche 1) |
| G8 | Release | La `v0.3.0` sort après la vérification en jeu de la tranche 2 ; aucune PR de cette tranche n'est fusionnée avant |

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

### 6.1 Les blocs

Tous passifs : ils ne sonnent que derrière un ampli. Chacun porte le logo du mod ; les enceintes l'ont sur leur grille.

- **Module de line array** : boîte large et basse d'**un bloc de large**, avec des joues en trapèze et des accroches devant et derrière, comme un module de festival. Design **D** choisi par l'utilisateur : cadre acier de tournée, barres d'accroche apparentes, logo à gauche sur la grille. 2 haut-parleurs de 10" et un pavillon d'aigus. Directivité très large à l'horizontale, très étroite à la verticale. Il n'existe pas seul dans le monde : il fait partie d'une colonne (6.2).
- **Caisson de festival** : double 18", le plus de basses du mod, un bloc, comme le module. Design **A** choisi par l'utilisateur : deux 18" côte à côte, évents dessus et dessous, avec les joues et les plaques d'accroche du module. Il se groupe avec les caissons de festival voisins comme les caissons actuels.
- **Bumper** : cadre d'accroche d'un bloc, design **A** choisi par l'utilisateur (cadre plat en acier, manille au milieu), **sans logo** et sans prise. Il se pose sous la face inférieure d'un bloc solide ou d'un moteur à chaîne (colonne suspendue), ou sur un caisson de festival (colonne au sol, comme un vrai ground stack).
- **Moteur à chaîne** : bloc qui monte et descend une colonne suspendue (6.5). Design **A** choisi par l'utilisateur : moteur noir à bande jaune, pendu par son crochet, sac à chaîne sur le côté.
- **Grilles** : le module et le caisson ont une version avec et sans grille ; la grille s'enlève et se remet par un clic accroupi, comme sur les enceintes actuelles, et porte le logo du mod.

### 6.2 Colonnes (multibloc)

- La colonne est un **multibloc tenu par le bumper**. Le bumper garde la liste de ses modules (angle et grille de chacun), au plus **16**.
- **Ajouter un module** : avec un module en main, clic droit sur la face du dessous du dernier module (colonne suspendue) ou sur la face du dessus du dernier module (colonne au sol), comme on pose un bloc. Sur une colonne vide, on clique sur le bumper.
- **Le dessin** : toute la colonne est dessinée d'un seul tenant depuis le bumper. Les modules sont accrochés entre eux par l'avant, donc la colonne suit sa vraie courbe, avec n'importe quel angle.
- **Les collisions** : des blocs invisibles occupent les cases que touchent les modules dessinés ; leur forme suit les modules. On s'y cogne et un clic vise le module sous le curseur. Si une case nécessaire n'est pas libre, l'ajout ou le changement d'angle est refusé avec un message.
- **Retirer** : casser un module le fait tomber en objet avec tous les modules qui pendent dessous (ou qui sont posés dessus, au sol). Casser le bumper, ou lui retirer son support, rend toute la colonne en objets.
- **Les prises** (choix de l'utilisateur : « on branche les enceintes manuellement ») : chaque module a, au dos, les deux prises des enceintes actuelles (plaque acier, ligne de cuivre entre elles, on branche sur l'une ou l'autre). On les câble à la main avec le câble audio actuel : d'une sortie d'ampli vers un module, puis de module en module, comme les enceintes chaînées aujourd'hui. Un clic avec le câble vise la prise du module sous le curseur. Le bumper n'a pas de prise.
- **Les câbles suivent les modules** : le bout d'un câble branché sur un module est dessiné à la prise du module, à sa vraie place sur la courbe ; il suit quand l'angle change ou que la colonne monte ou descend. Si un câble devient trop long, il devient un bout libre, comme aujourd'hui quand une attache disparaît.
- **Voir ce qui est branché** : les câbles sont visibles au dos de la colonne ; chaque module a aussi un témoin au dos, vert quand il reçoit le signal, éteint sinon.

### 6.3 L'angle

- Un clic droit sur un module ouvre l'écran **« Colonne »** : un curseur d'angle par module, en crans de 0, 1, 2, 3, 5, 7 et 10°, et un schéma de côté de la courbe et de la zone couverte.
- L'angle d'un module est son écart avec le module précédent. Un module visé par le testeur montre son angle cumulé.
- Les angles sont gardés dans le bumper ; un module retiré puis remis revient à 0°.
- Le paquet de l'écran passe par le budget « commandes » et la vérification de portée.

### 6.4 Le son par module

- Chaque module a son motif de directivité (`RadiationPattern`), orienté selon l'angle cumulé de la colonne et placé à sa **vraie position sur la courbe** : le haut vise loin, le bas vise près.
- Les modules d'une colonne qui reçoivent le même signal (même sortie d'ampli, même canal et même bande) forment **une source sonore**. Pour chaque auditeur, le gain de chaque bande d'une source est la somme des contributions de ses modules (en puissance), calculée en `core` (classe testée en JUnit). Un module non branché reste muet.
- La charge d'une sortie d'ampli compte les modules qu'elle alimente, 1 000 W chacun, comme les enceintes chaînées aujourd'hui : une colonne de 8 câblée par paires tient sur un ampli de festival (4 sorties, 2 modules et 2 000 W par sortie), une colonne de 16 câblée par 4 en demande deux en bridge (4 modules, 4 000 W par sortie). Câbler trop de modules sur une sortie la surcharge, comme aujourd'hui.
- Le motif de la colonne est recalculé seulement quand elle change (angle, module ajouté ou retiré, câble, réglages acoustiques), hors du fil de rendu, comme les motifs de groupe (`GroupPatterns`).
- Pas de calcul d'interférences entre modules. Une colonne courbée couvre les angles plus également qu'une droite ; le son reste plus fort près de la colonne qu'au fond, par la seule distance.

### 6.5 Le moteur à chaîne

- Il se pose sous la face inférieure d'un bloc solide ; le bumper se pose sous le moteur, la chaîne entre les deux.
- Il monte ou descend la colonne **d'un bloc à la fois**, pour qu'elle ne reste jamais entre deux blocs : cases de collision, câbles et son changent d'un coup, à chaque pas.
- Commande : un clic droit sur le moteur ouvre ses deux boutons (monter, descendre), qui passent par le budget « commandes » et la vérification de portée. La chaîne fait au plus **16 blocs**. Le bumper ne monte pas plus haut que juste sous le moteur.
- Un pas est refusé avec un message si une case que la colonne occuperait n'est pas libre (sol, bloc, autre colonne).
- Casser le moteur fait tomber la colonne en objets, comme un bumper sans support.

### 6.6 Visuels

Chaque bloc (module, caisson, bumper, processeur, répartiteur, ampli de festival) passe par 3 ou 4 propositions rendues, choisies par l'utilisateur avant d'être dessinées pour de bon. Les enceintes sont montrées avec et sans grille. Les textures suivent les règles de `CLAUDE.md` (exemples vanilla, faces par côté, dossiers par famille).

## 7. Chiffres de départ

Réglables dans le fichier des profils (`config/ravecraft/server.json5`) comme les modèles actuels ; ajustés en jeu.

| Bloc | Puissance | Portée visée | Bande |
|---|---|---|---|
| Module de line array | 1 000 W | ~200 blocs dans l'axe pour une colonne de 8 | 70 Hz – 20 kHz |
| Caisson de festival | 2 500 W | ~150 blocs | 30 – 120 Hz |
| Ampli de festival | 4 × 2 500 W, ou 2 × 5 000 W en bridge | | |

## 8. Progression et recettes

- Module, caisson de festival, bumper et ampli de festival : palier 4. Leurs recettes demandent les composants les plus avancés du mod et un nouveau composant de palier 4, défini dans le plan.
- Processeur et répartiteur : palier 3, car ils servent aussi aux têtes actuelles.
- Recettes avec tags `c:` vérifiés à la source, objets ajoutés à `ConventionTagsTest`, traductions `en_us` et `fr_fr`, onglet créatif.

## 9. Cas limites

- Le bloc support d'un bumper ou d'un moteur disparaît : le bumper tombe en objet, la colonne aussi ; les câbles deviennent des bouts libres, comme aujourd'hui.
- La colonne monte ou descend alors qu'un câble branché sur un module devient trop long : ce câble devient un bout libre.
- Un module cassé ou retiré : ses câbles deviennent des bouts libres.
- Un module cassé au milieu d'une colonne : lui et ceux qui pendent dessous tombent en objets ; le reste de la colonne continue de sonner.
- Un bloc posé dans une case qu'occupe la colonne : impossible, la case est prise par un bloc invisible. Un bloc qui gêne l'ajout d'un module ou un nouvel angle : refus avec un message.
- Processeur sans entrée, ou sortie sans source : sorties muettes, vumètres immobiles.
- Monde existant : rien ne change sans les nouveaux blocs.
- Paquets des écrans : quotas, portée, chunk chargé, valeurs bornées à la réception.

## 10. Découpage en PR

1. `feat/system-processor` : processeur (bloc, réglages, son, charge, écran, testeur, popup), sorties en trait cuivre.
2. `feat/festival-amp` : répartiteur et ampli de festival, couleur blanche dans la charte.
3. `feat/line-array` : module, caisson de festival, bumper, colonnes, angles, son par module.
4. Plus tard, avec sa propre spec : soundsystem de rave.

Chaque PR a son plan, ses tests et sa vérification en jeu. Aucune n'est fusionnée avant la `v0.3.0`.

## 11. Tests

- JUnit (`core`) : bornes de `ProcessorSettings` ; charge avec gain de sortie, limiteur et mute ; préréglages ; routage du répartiteur ; canaux et paires de l'ampli de festival (les deux amplis actuels inchangés) ; angle cumulé ; somme des modules par auditeur ; géométrie de la colonne (position et angle de chaque module, cases occupées, cases après un pas du moteur) ; sources formées par les modules qui reçoivent le même signal ; charge d'une sortie qui alimente plusieurs modules ; règles de pose (bumper, moteur, sol, 16 au plus).
- GameTests : lecteur → processeur → ampli de festival → colonne ; module cassé au milieu ; bumper qui perd son support ; case gênée ; câble branché à la main sur un module puis de module en module ; câbles qui suivent un changement d'angle et un pas du moteur ; pas refusé par un bloc ; câble trop long devenu bout libre ; réglages du processeur et angles gardés dans l'objet ; paquets hors de portée refusés.
