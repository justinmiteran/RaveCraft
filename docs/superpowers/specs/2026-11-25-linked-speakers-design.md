# Enceintes reliées — spec de conception

Suite de la tranche « Enceintes reliées » ([SPEC](../../SPEC.md), gamme d'enceintes et amplification), après la direction du son calculée ([2026-11-25-speaker-radiation-design.md](2026-11-25-speaker-radiation-design.md)). Cette spec couvre toutes les PR restantes de la tranche.

## 1. Objectif

Un lecteur joue un morceau dans plusieurs enceintes reliées par des câbles. Toutes jouent en même temps, chacune à sa place. On compose un système avec des têtes (médiums et aigus), des caissons (graves), des pieds et des câbles.

### Critères de réussite

- Poser un lecteur, deux têtes et un caisson, les relier, lancer un morceau : tout joue ensemble, sans écho ni décalage.
- Brancher une enceinte pendant un morceau : elle joue tout de suite la même chose que les autres.
- À distance égale, une enceinte plus puissante s'entend plus fort, et pas seulement plus loin.
- Des enceintes collées s'entendent comme une seule grande enceinte, plus forte et plus dirigée.
- Un câble pendu se voit, suit les enceintes et n'est jamais coupé.

### Découpage

| PR | Branche | Contenu | Sections |
|---|---|---|---|
| 2a | `feat/linked-speakers` | Lecteur, quatre enceintes, grille, pieds, câble simple, son synchronisé (mono) | 3 à 7, 12 |
| 2b | `feat/speaker-groups` | Puissance qui règle le volume, enceintes collées rendues comme une seule | 8, 9 |
| 3 | `feat/cable-laying` | Câble fixé d'un clic aux murs, au sol et au plafond | 10 |
| 4 | `feat/stereo` | Sorties gauche et droite, bouton mono/stéréo | 11 |

## 2. Décisions

| # | Décision | Écarté |
|---|---|---|
| D1 | Le lecteur est un bloc à part, sans son propre. Seul un clic sur lui ouvre l'écran | Écran ouvert depuis n'importe quelle enceinte reliée |
| D2 | Têtes et caissons sont amplifiés : ni puissance ni volume propres, tout se règle sur le lecteur | Réglage par enceinte ; amplis séparés (tranche 2) |
| D3 | Les enceintes portable et de soirée restent autonomes | Les relier au lecteur |
| D4 | Deux séries de tête et de caisson, de sons différents | Une seule série |
| D5 | La grille est un objet qu'on enlève, remet et teint ; un seul objet pour les quatre enceintes ; aucun effet sur le son | Une grille par enceinte ; grille fixe |
| D6 | Un objet câble par attache, rendu au débranchement | Touret ; longueur payée au bloc |
| D7 | Le câble est plein : rien ne le coupe, sauf une portée devenue trop longue entre deux attaches : il se coupe alors en bouts libres (§ 10) | Câble cassé par un bloc ou une explosion |
| D8 | Le réseau transporte un seul flux ; chaque client le copie vers toutes les sorties | Un flux par enceinte |
| D9 | Les câbles vivent dans un `SavedData` par monde, seule source de vérité | Liens stockés dans chaque block entity |
| D10 | Les watts et décibels de la config règlent la portée **et** le volume, avec l'enceinte portable pour repère | Portée seule ; bonus au-dessus de l'enceinte de soirée |
| D11 | Un groupe réunit des enceintes **du même modèle** ; tête et caisson collés restent deux sources synchronisées | Un groupe de modèles mélangés |
| D12 | Trépied réglable par blocs entiers, de 1 à 3 | Réglage au demi-bloc : l'enceinte sortirait de sa case |

## 3. Blocs et objets

| Bloc ou objet | Identifiant | Modèle | Icône |
|---|---|---|---|
| Lecteur | `media_player` | rack 1, logo sur le dessus (`gen5.rack(1)`) | façade (lecteur 1) |
| Tête série 1 | `rubber_top` | caoutchouc noir (`gen2.s1_top`) | série A |
| Caisson série 1 | `rubber_sub` | caoutchouc noir (`gen2.s1_sub`, sans grille : capuchon cuivre de `icons5.sub1_off`) | série A |
| Tête série 2 | `molded_top` | plastique gris (avec grille `gen2.s2_top(True)`, sans `gen3.s2v_top(2)`) | série A |
| Caisson série 2 | `molded_sub` | plastique gris (avec grille `gen2.s2_sub(True)`, sans `gen3.s2v_sub(2)`) | série A |
| Grille | `speaker_grille` | — | grille 1 |
| Trépied | `speaker_tripod` | T3, sections et bagues de cuivre (`gen7_tripod.tripod(…, 3)`) | pied 2 (`icons7.t1`) |
| Tour | `speaker_truss` | treillis d'acier (`gen4.st_truss`) | tour 2 (`icons7.w1`) |
| Câble | `audio_cable` | fil de 1 px teint, prises en cuivre | 11e (`icons4.e_`), fil teint |

Les générateurs sont dans `art/proposals/linked-speakers/` (non suivi par git) : les textures retenues sont portées dans `tools/textures/`, les modèles dans `art/models/`. Les modèles de bloc de Minecraft 26.3 acceptent les rotations libres sur trois axes, les pattes du trépied y passent donc telles quelles.

Chaque icône d'enceinte existe avec grille (teintée) et sans grille. Les composants et leurs recettes sont au § 12.

### 3.1 Lecteur

- Se pose face au joueur, comme une enceinte. Identité, file et réglages sont ceux d'une enceinte (`SpeakerData`) et restent dans l'objet quand on le casse.
- Même écran qu'une enceinte : file, lecture, volume, marche/arrêt. La bande de couleur est celle par défaut, le lecteur ne se teint pas.
- Deux sorties à l'arrière : gauche et droite. En mono (seul mode avant la PR 4), les deux portent le même son.
- Sans enceinte branchée, il avance dans le morceau en silence.
- Cassé, dans un chunk déchargé ou transporté : il garde sa file et se met en pause. En objet, il ne joue pas et ne se porte pas sur le dos.

### 3.2 Têtes et caissons

- Aucun écran. Une LED à l'arrière s'allume quand l'enceinte est reliée à un lecteur allumé (état de bloc `lit`).
- Deux prises identiques à l'arrière : l'entrée et la sortie ne se distinguent pas, le jeu trouve le sens.
- **Pose** : une tête se pose au sol, sur une tête, sur un caisson ou sur un pied ; un caisson au sol ou sur un caisson. Un caisson est refusé sur une tête et sur un pied, avec un message. Les deux séries se mélangent.
- Casser une enceinte (ou un lecteur) laisse ses câbles en bouts libres à l'attache la plus proche ; un câble sans attache tombe en objets (spec des bouts libres, § 5). La grille reste sur l'objet enceinte.
- Étanches (`waterlogged`) comme les enceintes existantes.

### 3.3 Grille

- Une enceinte fabriquée a une grille noire.
- **Accroupi + clic droit main vide** sur l'enceinte : la grille va dans l'inventaire (au sol s'il est plein). **Clic droit avec une grille** : elle se remet si la place est libre.
- La grille se teint comme les enceintes existantes (`DYED_COLOR`, teinture à la table de craft). Le logo n'est que sur la grille.
- Teindre une enceinte avec grille teint sa grille ; sans grille, la recette ne s'applique pas (ingrédient à composants de Fabric).
- L'objet enceinte porte le composant `ravecraft:grille` (présente ou non) et `DYED_COLOR` pour la couleur.

### 3.4 Pieds

- **Tour** : se pose et s'empile comme un bloc. Reçoit une tête.
- **Trépied** : occupe de 1 à 3 cases de haut (états `height` et `part`). Casser une case casse tout et rend un objet.
  - **Clic droit main vide** : monte d'un bloc. **Accroupi + clic droit main vide** : descend d'un bloc.
  - La tête posée dessus se déplace avec sa grille et ses câbles, sans interrompre le son.
  - Refusé, avec un message et sans rien changer : case du dessus occupée, autre chose qu'une seule tête sur le plateau, câble qui dépasserait sa longueur maximale, hauteur 1 ou 3 atteinte.
  - Le plateau ne reçoit qu'une tête. Retirer le trépied sous une tête la fait tomber en objet, comme tout support.

## 4. Câble simple (PR 2a)

### 4.1 Geste

1. Clic droit, câble en main, sur un appareil (lecteur, tête ou caisson) : le câble part de la prise visée, ou de la première prise libre si le clic n'en vise aucune. Il pend jusqu'à la main du joueur ; les autres joueurs le voient aussi.
2. Clic droit sur un second appareil : le câble est posé et **un objet** est consommé (aucun en créatif).
3. **Annuler** : accroupi + clic dans le vide. Annulé aussi si le joueur lâche l'objet câble ou passe à un câble d'une autre couleur, s'éloigne au-delà de la longueur maximale, change de monde, meurt ou se déconnecte, ou si l'appareil de départ est cassé. Rien n'est consommé.
4. **Débrancher** : clic droit main vide sur une prise occupée. Le câble revient dans l'inventaire avec sa couleur, ou au sol s'il est plein.

Pile de 64.

**Couleur.** Le câble est noir par défaut et se teint à la table de craft (`DYED_COLOR`) comme les enceintes et la grille, avec la recette de teinture vanilla (`DyeRecipe`, `ravecraft:audio_cable_dyed`) : un câble et une ou plusieurs teintures, mélangées selon les règles vanilla (`DyedItemColor.applyDyes`). Un câble déjà teint se reteint. Une teinture par câble ; Maj + clic teint la pile entière, un câble à la fois.

- L'icône se teint sur son fil ; le lien et la prise restent en cuivre. Deux couches : `audio_cable` (fil en gris, teint) et `audio_cable_overlay` (cuivre).
- Le câble en main, le câble qui pend pendant le geste et le câble posé ont la couleur de l'objet. La couleur est celle du segment : deux câbles d'un même appareil peuvent être de couleurs différentes.
- La couleur est enregistrée et revient sur l'objet rendu, que le câble soit débranché ou tombe à la casse d'un appareil. Les câbles de couleurs différentes ne s'empilent pas.
- Elle n'a aucun effet sur le son ni sur ce qui se branche.

### 4.2 Règles

Chaque prise reçoit un câble au plus. Un lecteur et ses enceintes forment donc au plus deux chaînes, une par sortie. Sont refusés avec un message :

| Cas | Message |
|---|---|
| Distance entre les deux prises au-delà de `maxCableLength` (12 blocs) | Câble trop court |
| Aucune prise libre | Plus de prise libre |
| Les deux bouts sont le même appareil, ou deux appareils de la même chaîne (boucle) | Ces appareils sont déjà reliés |
| Les deux chaînes mènent à deux lecteurs | Un seul lecteur par système |
| Plus de `maxLinkedSpeakers` (64) enceintes sur un lecteur | Trop d'enceintes reliées |

Relier les deux chaînes d'un même lecteur est aussi une boucle. Les distances entre deux prises sont mesurées en ligne droite ; un bloc entre les deux ne gêne pas (D7). `maxCableLength` (1 à 64), `maxLinkedSpeakers` (1 à 256) et `maxCableClips` (128 par défaut, 0 à 512) sont dans `server.json5`.

### 4.3 Serveur

- **`core.cable.CableGraph`** (Java pur) : prises (`SocketRef` : position et numéro 0 ou 1) et segments (deux prises, couleur). Il vérifie un branchement (`connect` renvoie un résultat nommé), débranche, déplace un appareil, retire un appareil, et donne la liste ordonnée des enceintes de chaque sortie d'un lecteur. La nature de chaque appareil (lecteur ou enceinte, modèle) y est mémorisée : un chunk déchargé ne coupe pas la chaîne.
- **`world.cable.CableNetwork`** : `SavedData` par monde qui porte le graphe. Toute modification marque les appareils touchés : mise à jour de leur block entity (`sendBlockUpdated`), de leur LED et des sorties de la session. Quand un chunk qui porte des appareils se décharge et que les câbles ont changé, le fichier des câbles est enregistré tout de suite, avec les blocs : un serveur coupé sans sauvegarde ne perd plus les câbles branchés depuis la dernière sauvegarde automatique.
- Un appareil retiré du monde, même par une commande, quitte le graphe ; ses câbles tombent en objets à sa place. Au chargement d'un chunk, un appareil du graphe dont le bloc n'existe plus en est retiré.
- **`world.cable.PendingCables`** : départs en cours, par joueur, en mémoire seule.
- Aucun parcours par tick : le graphe ne bouge que sur événement. Seule la distance des départs en cours est vérifiée à chaque tick.

### 4.4 Rendu

- La block entity d'un appareil synchronise ses segments (autre bout, position exacte des deux prises, couleur). Le bout dont la position est la plus petite (y, puis z, puis x) dessine le segment, une seule fois.
- **`core.cable.CableCurve`** (Java pur) : points d'une chaînette entre deux prises, avec un mou fixe de 8 % et au plus 24 morceaux. Les côtés de la section carrée du tube suivent l'horizontale perpendiculaire au plan vertical où pend le câble (ou, quand le câble part dans ce sens, comme à une prise, l'orientation de la section précédente) : le câble ne se tord pas et chaque face garde la même teinte tout du long. La gaine est plaquée à un texel par pixel le long du câble, une colonne de texture par face. La courbe ne traverse pas le sol sous sa corde : un point plus bas que les deux prises de plus de 1,5 bloc est ramené à cette hauteur. Côté client, un point qui entrerait dans une des boîtes de la forme de collision d'un bloc (pas dans tout son cube : le câble passe à côté d'une tête plus étroite que son bloc) se pose sur le dessus de cette boîte, et de toute la pile de blocs au-dessus (le câble repose sur le sol), et un morceau qui couperait un bloc, contrôlé en 8 endroits, y reçoit les points où il y entre et en sort, posés dessus, cinq fois au plus et jusqu'à 96 points, pour que le câble longe l'arête au lieu de la traverser ; la courbe du câble dessiné part du bout de chaque prise, 2 pixels derrière l’appareil, pour ne pas longer sa face arrière, et le câble traverse ce bout jusqu’à la prise pour en sortir visiblement ; ce sol est relu une fois par seconde.
- Tube carré de 1 px, éclairé par la lumière de chaque point, prise de cuivre à chaque bout. Distance d'affichage : 64 blocs, mesurée depuis le point du câble le plus proche (prise, attache ou point de la courbe), et non depuis l'appareil qui le dessine. Un câble n'est dessiné que si l'appareil qui le dessine est chargé chez le client : quand le chunk de cet appareil n'est pas chargé, le câble n'apparaît pas, même si le reste du câble est tout près.
- `CablePendingPayload` (S→C) : joueur, prise de départ et couleur, ou rien ; envoyé à ceux qui voient le joueur.

## 5. Session et réseau (PR 2a)

- **`SpeakerHandle.outputs()`** : les sorties d'une session. Une enceinte autonome en a une, elle-même ; un lecteur a les enceintes de ses chaînes dont le chunk est chargé.
- **`StreamOutputsPayload`** (S→C) : identifiant, monde et liste (position, modèle), 256 au plus ; le client lit l'orientation dans l'état du bloc. Envoyé avec `SpeakerHostPayload` : au départ, à chaque changement du graphe ou des chunks chargés, et à chaque nouvel auditeur avant son premier bloc de son.
- `SpeakerHostPayload.kind` devient optionnel : vide pour un lecteur, qui n'émet rien.
- **Auditeurs** : joueurs qui suivent le chunk d'au moins une sortie **et** qui sont dans le rayon de relais de cette sortie. Le volume est celui du lecteur.
- Le réseau audio ne change pas : un flux par session, quel que soit le nombre d'enceintes.
- La limite de sources par client (`maxSources`, 8) ne change pas : les sorties les plus fortes à l'oreille en prennent une, les autres restent muettes mais synchronisées.

## 6. Rendu synchronisé (PR 2a)

Toutes les sorties d'une session sortent de la même horloge, celle du périphérique audio. Le retard dû à la distance n'est pas simulé : il ferait entendre un écho.

- **`RenderSession`** remplace `RenderStream` comme propriétaire du flux : elle tire chaque bloc de 100 ms **une seule fois** de `StreamPlayout` et garde les derniers (`core.audio.stream.BlockRing`, 8 blocs numérotés). `nextBlock()` garde un seul consommateur.
- **`RenderOutput`** (une par enceinte) : position, axe, modèle, filtres (égaliseur, direction, étouffement), occlusion, réverbération, gain et source éventuelle. Elle demande un bloc par son numéro.
- **Départ** : toutes les sorties choisies remplissent leurs tampons, puis démarrent par un seul `alSourcePlayv`.
- **Arrivée en cours** (nouvelle enceinte, sortie devenue plus forte) : elle met en file le bloc que joue la sortie de référence et les suivants, se place à son décalage (`AL_SAMPLE_OFFSET`) et démarre. Le décalage de la référence ne change qu'à chaque passage du mixeur : il est lu avant et après, et s'il a bougé la source est arrêtée et l'essai refait (3 fois au plus). Fondu d'entrée de 20 ms.
- **Décrochage** : si une source de la session s'est vidée, toutes s'arrêtent et repartent ensemble, comme au départ.
- **Sans source** : la sortie ne filtre rien. `VirtualPacer` cadence la session seulement si aucune de ses sorties n'a de source.
- `SourceSelector` classe des clés (session, sortie). `heard()` d'une session est le plus fort de ses sorties. L'occlusion et la réverbération traitent chaque sortie comme un flux d'aujourd'hui, dans le même budget.
- Les enceintes portable et de soirée passent par le même chemin avec une seule sortie : leur son ne change pas.

## 7. Son des quatre enceintes (PR 2a)

`SpeakerKind` gagne `RUBBER_TOP`, `RUBBER_SUB`, `MOLDED_TOP`, `MOLDED_SUB`.

| Enceinte | Puissance | Sensibilité | Niveau à 1 m | Portée | Bande |
|---|---|---|---|---|---|
| Tête 1 | 150 W | 90 dB | 111,8 dB | 154 blocs | au-dessus de 70 Hz |
| Caisson 1 | 300 W | 88 dB | 112,8 dB | 173 | 40 à 120 Hz |
| Tête 2 | 100 W | 93 dB | 113,0 dB | 178 | au-dessus de 90 Hz |
| Caisson 2 | 350 W | 86 dB | 111,4 dB | 149 | 30 à 100 Hz |

- `DeviceProfile` gagne `lowCutHz` et `highCutHz` (0 = aucun) : deux filtres de 24 dB par octave (Linkwitz-Riley) appliqués dans l'égaliseur. Portable et soirée : 0 et 0. La coupure de basses existante reste à 0 dB pour les quatre.
- Les quatre profils sont dans `server.json5`, comme les deux existants, avec les mêmes bornes ; `lowCutHz` et `highCutHz` sont aussi réglables (0, ou 20 à 20 000 Hz).
- Le niveau à 1 m est celui de la bande jouée.

| Caisse (L × H × P) | Haut-parleurs |
|---|---|
| Tête 1 : 0,75 × 1 × 0,69 | rayon 15 cm sous 1 500 Hz (0,15 m sous le centre) ; pavillon de rayon 5 cm au-dessus (0,3 m au-dessus) |
| Tête 2 : 0,875 × 1 × 0,75 | rayon 12,5 cm sous 1 300 Hz (0,19 m sous le centre) ; pavillon de rayon 9 cm au-dessus (0,3 m au-dessus), plus étroit |
| Caisson 1 : 1 × 1 × 1 | rayon 23 cm sous 120 Hz, au centre |
| Caisson 2 : 1 × 1 × 0,94 | rayon 20 cm sous 100 Hz (0,12 m au-dessus du centre) |

Une bande que l'enceinte ne joue pas (au moins 20 dB sous sa bande la plus forte dans l'axe) reprend les valeurs de la bande jouée la plus proche : elle ne doit ni fausser le classement ni produire de division par presque zéro. Une `Error` pendant le calcul des motifs est écrite dans le journal, et l'enceinte joue sans direction.

Ces valeurs sont un point de départ : elles se corrigent à l'oreille pendant la vérification en jeu.

L'infobulle de chaque enceinte montre puissance, sensibilité, portée et direction, comme aujourd'hui, et la bande jouée.

## 8. Puissance et volume (PR 2b)

La force d'une enceinte vient de ses watts et de ses décibels, déjà dans la config : `niveau à 1 m = sensibilité + 10·log10(watts)`. La portée en vient déjà. Le volume en vient maintenant aussi :

```
force  = 10^((niveau à 1 m − referenceLevelDb) / 20)
gain   = min(1, volume × force / max(d, 1)^rolloff) × fondu(portée) × direction
```

- **`referenceLevelDb`** : nouveau réglage de `server.json5`, 98 par défaut (bornes 70 à 130). C'est le niveau de l'enceinte portable d'origine, dont le son ne change donc pas.
- Le gain reste plafonné à 1 : plus une enceinte est puissante, plus loin elle s'entend à plein volume.
- La portée, le rayon de relais, le curseur et le caractère de chaque enceinte ne changent pas. Toutes les enceintes s'éteignent maintenant au même volume, très faible, au bout de leur portée.
- `AcousticSettingsPayload` transporte le nouveau réglage. Un fichier de config existant prend la valeur par défaut.

Gain dans l'axe, volume à fond, sans obstacle et avant le fondu :

| Enceinte | Plein volume jusqu'à | 5 blocs | 20 blocs | 60 blocs |
|---|---|---|---|---|
| Portable | 1,0 bloc | 20 % | 5 % | hors portée |
| Soirée | 3,1 | 62 % | 15 % | 5,2 % |
| Tête 1 | 4,9 | 98 % | 24 % | 8,1 % |
| Caisson 1 | 5,5 | 100 % | 27 % | 9,1 % |
| Tête 2 | 5,6 | 100 % | 28 % | 9,4 % |
| Caisson 2 | 4,7 | 94 % | 24 % | 7,8 % |

L'enceinte de soirée devient environ 10 dB plus forte : à réécouter en jeu.

## 9. Groupes d'enceintes (PR 2b)

- **Un groupe** : des enceintes du même modèle, reliées au même lecteur, sur le même canal (PR 4), qui se touchent par une face, dans une boîte d'au plus 8 blocs de côté. Au-delà, le reste forme un autre groupe. Le découpage part de la position la plus petite (y, z, x) : le résultat ne dépend pas de l'ordre de pose.
- **`core.acoustics.radiation.SpeakerGroups`** (Java pur) fait ce découpage chez le client, à partir des sorties reçues, seulement quand elles changent.
- **Direction** : un groupe est une seule `Cabinet` avec tous les haut-parleurs, chacun à sa position et tourné comme son enceinte. `RadiationPattern` donne, par bande, le gain de la somme par rapport à une enceinte seule dans son axe : environ +6 dB par doublement pour les graves, +3 dB pour les aigus. La boîte équivalente est celle qui englobe le groupe.
- **Niveau** : celui d'une enceinte plus `10·log10(n)` pour la portée (plafonnée à `maxRange`, 256) et pour la force du § 8 ; l'excédent des graves vient du motif.
- **Rendu** : une seule `RenderOutput`, placée au centre du groupe. La distance est mesurée jusqu'à l'enceinte la plus proche, la direction depuis le centre. Longer un mur ne fait donc pas baisser le son.
- Une enceinte qui rejoint ou quitte un groupe ne coupe pas le son : l'ancienne et la nouvelle sortie se croisent en 200 ms.
- Le motif d'un groupe est calculé hors du thread de rendu et gardé par forme (modèle, positions relatives, orientations), 64 formes au plus. En attendant, le groupe prend le motif d'une enceinte seule.
- Le serveur calcule la même portée de groupe pour le rayon de relais.

Exemple : 8 Têtes 1 collées donnent 120,8 dB, portée 256 blocs, plein volume jusqu'à 13,8 blocs et 69 % à 20 blocs.

## 10. Pose du câble (PR 3)

- Câble en main et départ en cours, clic droit sur une surface solide (mur, sol, plafond) : une **attache** s'y fixe à l'endroit visé, un objet est consommé et le câble repart de là, dans la même couleur. La longueur maximale vaut entre deux attaches voisines.
- Clic sur un appareil : le câble est posé, avec toutes ses attaches. Annuler rend les objets déjà consommés.
- Un départ dont le chunk n'est plus chargé (le joueur s'en est éloigné en posant des attaches) est gardé : la portée se mesure depuis la dernière attache. Seul un appareil vraiment retiré, dans un chunk chargé, annule le départ. Tant que le chunk du départ n'est pas chargé, le câble ne peut pas être branché : le clic sur l'appareil d'arrivée affiche « Le départ du câble est trop loin : rapprochez-vous-en » et le départ reste en cours.
- `CableGraph` : un segment porte sa liste d'attaches (position exacte, face), `maxCableClips` au plus (128 par défaut, réglable de 0 à 512).
- Débrancher rend un objet par attache et un pour le branchement.
- Le bloc qui porte une attache disparaît (cassé, explosion, commande) : l'attache aussi, et son objet tombe là. Si la portée entre ses voisines (attaches ou prises) reste dans la longueur maximale, le câble s'y tend. Sinon **le câble se coupe en deux bouts libres**, chacun pendant à la dernière attache de son côté, et les enceintes en aval quittent la chaîne (voir [2026-12-01-loose-cable-ends-design.md](2026-12-01-loose-cable-ends-design.md), § 5). Un côté sans attache se débranche et rend son unité ; débrancher à la main fait toujours tomber le câble en objets.
- Rendu : la chaînette du § 4.4 entre attaches voisines. Le bloc qui porte une attache ne soulève jamais la portée qui touche cette attache plus haut que la plus haute de ses deux extrémités : un câble qui contourne l'angle d'un bloc, d'une attache sur une face à une attache sur la face voisine, coupe ce petit angle au lieu de monter sur le bloc. Comme au § 4.4, la distance d'affichage de 64 blocs se mesure depuis le point du câble le plus proche, et le câble n'est dessiné que si l'appareil qui le dessine est chargé chez le client. Chaque attache est une **patte en cuivre** (choisie parmi quatre maquettes) : une plaque de 3 × 3 px et 0,5 px d'épaisseur plaquée contre la face, et un anneau de 1 px de large qui entoure le câble, du même cuivre que les prises.

## 11. Stéréo (PR 4)

- Bouton mono/stéréo dans l'écran du lecteur, **mono par défaut**, enregistré avec lui. Les enceintes portable et de soirée restent mono.
- En stéréo, la chaîne de la sortie gauche joue le canal gauche, celle de droite le canal droit. Les caissons jouent la somme des deux.
- Choix de la sortie : la prise visée au moment du branchement (§ 4.1). Les deux sorties sont repérées sur le modèle.
- Réseau : le morceau est envoyé en Opus stéréo (96 kbit/s, au lieu de 64 en mono), dans le même débit autorisé. Un morceau mono joue le même son des deux côtés.
- Changer de mode pendant un morceau le reprend à la même position, en moins d'une seconde.
- `StreamOutputsPayload` gagne le canal de chaque sortie.

## 12. Composants et recettes (PR 2a)

### 12.1 Composants

| Objet | Identifiant | Texture retenue | Se fait |
|---|---|---|---|
| Moteur d'aigus | `horn_driver` | `parts2.hb` | table |
| Grand haut-parleur de grave | `large_woofer` | `parts2.bb` | table |
| Connecteur mâle | `male_connector` | `parts6`, mâle 1 | table |
| Connecteur femelle | `female_connector` | `parts6`, femelle B | table |
| Écran | `display_screen` | `parts2.sc` | graveur |
| Gaine | `cable_sheath` | `parts2.ge` | extrudeuse |
| Moule à gaine | `sheath_mold` | moule vierge à trois rainures (`crafts2`) | table |

Les textures sont portées dans `tools/textures/machine_parts.py`, dans le style des composants existants : pas de contour noir, du grain, 6 à 8 tons par matière. Le cuivre du câble, des connecteurs et des prises a la même palette.

### 12.2 Table de craft

Chaque ligne de la grille est donnée entre barres, « · » est une case vide.

| Objet | Grille | Ingrédients | Rend |
|---|---|---|---|
| Moteur d'aigus | `·M·` / `IVI` / `·N·` | M membrane, I fer, V bobine mobile, N aimant en néodyme | 1 |
| Grand haut-parleur | `·R·` / `IWI` / `·N·` | R membrane renforcée, I fer, W haut-parleur de grave, N aimant en néodyme | 1 |
| Connecteur mâle | `n` / `C` / `t` (colonne) | n pépite de fer, C cuivre, t gaine | 4 |
| Connecteur femelle | `nCn` / `·S·` | n pépite de fer, C cuivre, S plaque de plastique | 4 |
| Moule à gaine | sans forme | moule vierge, fil de cuivre | 1 |
| Grille | `SXS` / `XCX` / `SXS` | S plaque de plastique, X barreaux de fer, C cuivre | 4 |
| Câble | `·t·` / `kwk` | t gaine, k connecteur mâle, w fil de cuivre | 2 |
| Lecteur | `IsI` / `cUc` / `fPf` | I fer, s écran, c circuit simple, U puce, f connecteur femelle, P boîtier en plastique | 1 |
| Tête 1 | `SGS` / `hAW` / `SfS` | S plaque de plastique, G grille, h moteur d'aigus, A carte d'amplification, W haut-parleur de grave, f connecteur femelle | 1 |
| Caisson 1 | `SGS` / `AzA` / `SfS` | comme la Tête 1, z grand haut-parleur | 1 |
| Tête 2 | `PGP` / `hAW` / `PfP` | comme la Tête 1, P boîtier en plastique | 1 |
| Caisson 2 | `PGP` / `AzA` / `PfP` | comme le Caisson 1, P boîtier en plastique | 1 |
| Trépied | `·S·` / `ICI` / `I·I` | S plaque de plastique, I fer, C cuivre | 1 |
| Tour | `IXI` / `X·X` / `IXI` | I fer, X barreaux de fer | 2 |
| Câble teint | sans forme (§ 4.1) | câble, une ou plusieurs teintures | 1 |
| Grille teinte | sans forme | grille, une ou plusieurs teintures | 1 |
| Enceinte teinte | sans forme | tête ou caisson avec grille, une ou plusieurs teintures | 1 |

Une grille de n'importe quelle couleur entre dans la recette d'une enceinte, qui sort toujours avec une grille noire.

### 12.3 Machines

| Machine | Entrée | Sortie |
|---|---|---|
| Graveur | 1 verre, 1 circuit simple, 1 poudre lumineuse | 1 écran |
| Extrudeuse | 1 plaque de plastique, moule à gaine (non consommé) | 2 gaines |

### 12.4 Tags, déblocage, onglet

- Tags communs, vérifiés dans Fabric API (`ConventionalItemTags`, fabric-convention-tags-v2 4.10.5) : `IRON_INGOTS`, `COPPER_INGOTS`, `IRON_NUGGETS` (`c:nuggets/iron`), `IRON_BARS` (`c:bars/iron`), `GLASS_BLOCKS_COLORLESS`, `GLOWSTONE_DUSTS` (`c:dusts/glowstone`). Les teintures passent par `minecraft:dyes`, comme dans la recette vanilla.
- Les nouveaux composants n'ont pas de tag commun : Fabric n'en définit pas pour eux. `sheath_mold` entre dans `ravecraft:molds`.
- Déblocage : un critère par ingrédient distinct, comme les recettes existantes.
- Onglet créatif, le matériel d'abord : enceinte portable, enceinte de soirée, lecteur, tête et caisson en caoutchouc, tête et caisson moulés, trépied, tour, câble ; puis les machines, les composants par famille, chacune de la plus simple à la plus avancée (fils et connectique, aimants, membranes, plastique, électronique, haut-parleurs puis la grille), le moule vierge et les moules, les matières suivies chacune de leur bloc de stockage, les minerais et enfin la famille du schiste. Il remplace l'ordre de la chaîne de la spec des matériaux (§ 6.4).
- Les infobulles « Pour l'extrudeuse » et les pages JEI et REI viennent des recettes, sans travail propre à ces objets. Les teintures (enceintes, grille, câble) sont des recettes vanilla : JEI et REI les affichent sans code du mod.
- Noms en `en_us.json` et `fr_fr.json`.

## 13. Tests

**JUnit**
- `CableGraphTest` : branchement, refus du § 4.2 un par un, débranchement, retrait, déplacement, ordre des enceintes, chaîne à travers un appareil non chargé, aller-retour du codec.
- `CableCurveTest` : bouts exacts, mou, symétrie, prises à la verticale, longueur nulle.
- `BlockRingTest` : un bloc n'est tiré qu'une fois, deux lecteurs obtiennent le même, bloc trop ancien, numéros continus.
- `SourceSelectorTest` : clés (session, sortie). `EqualizerTest` : −24 dB par octave, 0 = intact.
- `PropagationTest` : tableau du § 8, plafond à 1, portable inchangée. `AcousticSettingsJsonTest` : ancien fichier, nouveaux réglages, bornes.
- `RadiationPatternTest` : bandes non jouées ; 2 caissons collés +6 dB dans les graves, 2 têtes entre +2 et +4 dB dans les aigus. `SpeakerGroupsTest` : contact, modèles différents, boîte de 8, indépendance de l'ordre.
- `TripodTest` : règles de hauteur et de refus.
- `ConventionTagsTest` : pépite de fer, barreaux de fer et poudre lumineuse ajoutés aux objets à demander par leur tag.

**GameTests**
- Brancher, débrancher et casser : objets rendus, LED, sorties de la session.
- Grille enlevée, remise, teinte, conservée par l'objet.
- Teinture : un câble avec une ou deux teintures, câble reteint, nom conservé, deux câbles refusés.
- Câble teint à la table, posé, débranché : même couleur sur le segment et sur l'objet rendu ; même chose quand l'appareil est cassé.
- Chaque recette du § 12 donne l'objet et la quantité attendus.
- Trépied monté et descendu avec une tête câblée ; refus avec la case occupée et avec un câble trop court.
- Lecteur cassé puis reposé : file conservée, en pause. Chaîne conservée après sauvegarde et rechargement.
- Caisson refusé sur un pied ; second lecteur et boucle refusés.

**En jeu**
- Deux têtes à 20 blocs l'une de l'autre, marcher entre les deux : pas d'écho. Brancher une troisième en cours de morceau.
- Huit sorties et plus, « Effets acoustiques » activés puis non, pause du jeu, rechargement des ressources : toujours synchronisées.
- Deux joueurs : l'un pose le câble, l'autre le voit pendre, puis l'entend jouer.
- Comparer les quatre enceintes, la portable et la soirée à 5 et 20 blocs.

## 14. Hors périmètre

- Amplis séparés, limite de puissance, câbles d'alimentation (tranche 2) ; blocs de festival (tranche 3).
- Retard dû à la distance, réglage de délai entre enceintes.
- Enceintes portable et de soirée reliées au lecteur.
- Égaliseur ou volume par enceinte.
