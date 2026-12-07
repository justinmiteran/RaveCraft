# Bouts libres de câble — spec de conception

Suite de la pose du câble ([2026-11-25-linked-speakers-design.md](2026-11-25-linked-speakers-design.md), § 10), sur la même branche `feat/cable-laying` (PR #33). La pose actuelle est trop rigide : on ne peut pas mettre une pose en pause, déplacer une partie d'un câble posé, et une seule casse fait tomber tout le câble.

## 1. Objectif

Un câble peut rester dans le monde avec un **bout libre** : branché à un appareil d'un côté, il pend de l'autre à sa dernière attache. Cette seule idée sert à la pause, aux casses et au déplacement.

### Critères de réussite

- Poser trois attaches, s'accroupir et cliquer : le câble reste au mur avec un bout qui pend. Le lendemain, cliquer sur ce bout reprend la pose là où elle était.
- Reprendre une attache au milieu d'un câble posé, la refixer ailleurs, puis cliquer sur l'autre moitié : le câble est de nouveau complet et le son repasse.
- Casser le bloc d'une attache ou une enceinte ne fait plus tomber le câble entier : il reste en place, avec des bouts libres.
- Le nombre de câbles dans le monde, l'inventaire et au sol ne change jamais au fil des gestes, à part ce qui tombe au sol.

## 2. Décisions

| # | Décision | Écarté |
|---|---|---|
| L1 | La pause se fait de deux façons : un bout libre laissé dans le monde, gardé entre les connexions, et une pose qui survit quand on change d'objet en main | Pause seulement en main ; pause seulement dans le monde |
| L2 | Si le bloc d'une attache casse et que la portée devient trop longue, le câble se coupe en deux bouts libres | Câble qui reste entier et dépasse la longueur ; débranchement d'un seul côté |
| L3 | Casser un appareil laisse un bout libre au lieu de faire tomber le câble | Câble qui tombe en objets, comme avant |
| L4 | Pour déplacer une partie du câble, on reprend une attache : le câble se coupe là et une moitié repart en pose | Glisser une attache d'un bloc à un autre ; les deux gestes |
| L5 | En reprenant une attache, le côté le plus court (le moins d'attaches jusqu'à son appareil) part en pose | Côté de la première prise ; deux bouts libres et un clic de plus |
| L6 | Le bout libre est un état du câble dans `CableGraph`, sauvegardé avec les câbles | Bloc « bout de câble » ; pose en cours sauvegardée dans le monde |

## 3. Le bout libre

- Un **câble à bout libre** est branché à **une** prise d'un appareil et tient par **au moins une** attache. Son bout libre est sa dernière attache, d'où pend un court bout de câble terminé par une fiche.
- Il ne transporte **pas de son**. Les systèmes, la chaîne des enceintes, le lecteur et les limites d'enceintes ne voient que les câbles complets.
- Il occupe la prise de son appareil : on ne peut pas brancher un autre câble sur cette prise.
- Un câble qui n'a plus d'appareil, ou plus d'attache pour pendre, tombe en objets.
- Il est sauvegardé dans le monde avec les câbles, dans un tronçon chargé ou non, et il est vu par tous les joueurs.
- Le dessin du bout qui pend et de sa fiche se choisit parmi 3 ou 4 maquettes avant d'être codé.

## 4. Gestes

Tous les gestes se font **câble en main**. Viser une attache revient à viser la face du bloc qui la porte : on prend l'attache dont le point de passage est le plus proche du point visé, à 3 px au plus. Sinon le clic garde son sens actuel (fixer une attache, brancher).

| Situation | Clic sur | Effet |
|---|---|---|
| Pose en cours | une face de bloc | fixe une attache (comme avant) |
| Pose en cours | une prise libre | branche le câble (comme avant) |
| Pose en cours | le bout libre d'un **autre** câble | **ressoude** : les deux deviennent un câble complet |
| Pose en cours, accroupi | n'importe où | **pause** : laisse un bout libre à la dernière attache ; sans attache, annule et rembourse (comme avant) |
| Pas de pose | un bout libre | **reprend** : le câble quitte le monde et repart en pose depuis sa dernière attache |
| Pas de pose | une attache d'un câble complet | **coupe** (§ 4.1) |
| Pas de pose | une attache d'un câble à bout libre | **rembobine** : cette attache et toutes celles jusqu'au bout sont rendues, et la pose repart de l'attache d'avant, ou de la prise s'il n'y en a pas |

### 4.1 Couper un câble complet

On reprend l'attache n° *i*. Les attaches avant elle forment un côté, celles après elle l'autre.

- Le côté qui a le moins d'attaches part en pose avec le joueur, depuis sa prise et avec ses attaches. En cas d'égalité, c'est le côté de la prise `a` du câble (la première dans son ordre).
- L'autre côté reste dans le monde comme câble à bout libre. S'il n'a aucune attache, il se débranche et rend son unité.
- L'attache reprise ne tombe pas : son unité paie le second morceau (§ 6).

### 4.2 Ressouder

- Le câble en pose (prise de départ, attaches) et le câble à bout libre visé (attaches, prise) forment un seul câble : prise de départ → attaches posées → attaches du bout libre, dans l'ordre inverse → prise du bout libre.
- On vérifie comme pour un branchement : la portée entre la dernière attache posée et le bout libre, le nombre total d'attaches, deux lecteurs, trop d'enceintes. Un refus garde la pose en cours et affiche le message habituel.
- Ressouder un câble sur lui-même est impossible : le bout libre d'un câble repris n'est plus dans le monde.
- Ressouder rend une unité (§ 6).

### 4.3 Pose en cours

- Changer d'objet en main **ne fait plus rien** à la pose.
- S'éloigner au-delà de la longueur maximale, changer de dimension, mourir, se déconnecter ou arrêter le serveur **laisse un bout libre** à la dernière attache. Sans attache, la pose est annulée et remboursée, comme avant.
- Si l'appareil de départ disparaît, la pose est annulée et remboursée, comme avant.
- Reprendre, rembobiner ou couper est refusé (message `start_unloaded`) quand l'appareil d'où la pose repartirait est dans un tronçon non chargé : une telle pose ne pourrait ni se brancher ni laisser un bout libre.

## 5. Casses

- **Bloc d'une attache disparu** : si la portée entre ses voisines tient, le câble se tend et l'attache tombe en objet (comme avant). Sinon :
  - un câble complet se coupe en deux câbles à bout libre, chacun pendant à la dernière attache de son côté ;
  - un câble à bout libre garde le côté de son appareil, qui pend à l'attache d'avant ; le reste tombe en objets ;
  - un côté sans attache se débranche et rend son unité ;
  - l'attache disparue ne tombe pas quand elle paie un second morceau (§ 6).
- **Appareil cassé** : chacun de ses câbles complets devient un câble à bout libre branché à l'autre appareil, qui pend à l'attache la plus proche de l'appareil cassé. Un câble sans attache, ou un câble déjà à bout libre branché à cet appareil, tombe en objets.
- **Appareil déplacé** (pied) : un câble à bout libre le suit si la portée jusqu'à sa première attache tient, comme un câble complet.
- **Débrancher à la main** reste comme avant : le câble tombe en objets. Pour un câble à bout libre, cela fait ses attaches plus une.

## 6. Compte des câbles

Un câble dans le monde vaut **une unité par morceau et une par attache**.

| Geste | Effet sur les unités |
|---|---|
| Fixer une attache | une unité consommée (comme avant) |
| Pause, reprise | rien |
| Couper (§ 4.1) | rien : l'attache reprise paie le second morceau ; un côté sans attache rend son unité |
| Rembobiner | une unité rendue par attache enlevée |
| Ressouder | une unité rendue |
| Bloc d'attache disparu, câble tendu | l'attache tombe (comme avant) |
| Bloc d'attache disparu, câble coupé | rien ; ce qui se débranche ou ne tient plus tombe |
| Appareil cassé | rien ; un câble qui ne tient plus tombe |

Ce compte est une fonction du cœur, et chaque geste a un test qui vérifie que le total ne change pas.

## 7. Architecture

### Cœur (`core.cable`, Java pur)

- `LooseCable(SocketRef socket, int color, List<Clip> clips)` : au moins une attache, au plus `Segment.MAX_CLIPS`, ordonnées depuis la prise.
- `CableGraph` garde les câbles à bout libre par prise. `freeSocket` et `at` en tiennent compte. `system`, `output`, `speakers` et `playerOf` les ignorent.
- Nouvelles opérations : `leave` (pause), `resume` (reprise), `join` (ressoudure, avec un `ConnectResult`), `pick` (coupe, § 4.1), `rewind` (rembobinage). `loseClipsAt` et `remove` laissent des bouts libres (§ 5). Chaque opération rend ce qui tombe ou est rendu, pour que la couche monde le donne.
- Un nouveau `ConnectResult.SAME_CABLE` n'est pas nécessaire : un câble repris n'est plus dans le monde (§ 4.2).

### Monde (`world.cable`)

- `CableNetwork` sauvegarde les câbles à bout libre dans un champ facultatif : un monde déjà sauvegardé se charge avec une liste vide.
- `PendingCables` suit le § 4.3. `Start` garde de quoi rendre un câble à bout libre.
- `CableGesture` reconnaît les nouveaux clics (§ 4).
- Les objets rendus et tombés suivent le § 6.

### Client

- `CableView` reçoit un drapeau `loose`. Le câble à bout libre passe par le même envoi que les autres câbles de l'appareil : il n'y a pas de nouveau paquet.
- `CableRenderer` dessine les portées jusqu'à la dernière attache, puis le bout qui pend et sa fiche.
- La pose en cours se dessine comme avant, même quand le joueur tient un autre objet.

## 8. Tests

- **JUnit (cœur)** :
  - pause, reprise ;
  - coupe : côté court, égalité, câble à une seule attache ;
  - rembobinage, y compris jusqu'à la prise ;
  - ressoudure réussie et chacun de ses refus ;
  - bloc d'attache disparu qui coupe un câble complet, puis un câble à bout libre ;
  - appareil cassé qui laisse des bouts libres ou fait tomber les câbles sans attache ;
  - prise occupée par un câble à bout libre ; câble à bout libre ignoré par les systèmes ;
  - compte des unités inchangé après chaque geste ;
  - lecture d'une sauvegarde sans bouts libres et du nouveau format.
- **GameTests** :
  - pause puis reprise ;
  - coupe d'un câble posé ;
  - ressoudure de deux bouts ;
  - bloc d'attache cassé, puis appareil cassé ;
  - déconnexion pendant une pose (bout libre laissé) ;
  - changement d'objet en main sans perte de la pose.
- **En jeu** : l'aspect du bout qui pend ; viser et reprendre une attache ; ressouder.

## 9. Hors périmètre

- Glisser une attache d'un bloc à un autre sans couper le câble.
- Reprendre une attache la main vide.
- Ressouder deux bouts libres sans pose en cours.

## 10. Retours des essais en jeu

Ces règles remplacent celles qui précèdent quand elles se contredisent.

| # | Règle |
|---|---|
| R1 | Changer d'objet en main pendant une pose **met la pose en pause** (bout libre à la dernière attache ; sans attache, annulée et remboursée). Remplace L1 sur ce point et la première ligne du § 4.3. |
| R2 | Un bout libre se vise largement : un clic sur n'importe quelle face de bloc à moins d'un demi-bloc (`LooseTail.LENGTH`) de sa dernière attache, ou de son bout qui traîne, le reprend. Les attaches visées exactement (§ 4, 3 px) passent avant. La pose repart toujours de la dernière attache. La même visée large vaut pour reprendre un bout libre et pour y ressouder la pose en cours (une attache visée exactement, puis les attaches de la pose elle-même (R6), passent avant ; une autre couleur reste refusée par `other_color`). |
| R3 | Main vide, clic sur une attache : elle revient dans l'inventaire (une unité). Le câble se tend si la portée tient, sinon il se coupe comme au § 5 (bloc d'attache disparu). Une attache seule d'un câble à bout libre : le câble n'a plus d'attache et tombe en objets. L'attache revient, sauf quand elle paie le second bout d'une coupe (§ 5, § 6) : alors rien ne revient. |
| R4 | Accroupi, main vide, clic sur une attache : tout le câble revient dans l'inventaire (ses attaches plus une). |
| R5 | Un joueur ne peut pas poser un bloc dans la case qui couvrirait une attache (case voisine de la face qui la porte). Les autres causes (chute de sable, piston, eau) ne sont pas bloquées. |
| R6 | Pendant une pose, un clic sur une attache **de cette pose** l'enlève avec toutes celles posées après elle ; elles sont rendues, et la pose repart de l'attache d'avant, ou de la prise. |
| R7 | Le rembobinage (essai 9) doit marcher en jeu par le vrai chemin du clic, pas seulement dans le cœur : un GameTest le vérifie en passant par l'objet en main. |
