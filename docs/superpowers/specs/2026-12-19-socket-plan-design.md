# Plan de prises : le rôle de chaque prise écrit à un seul endroit

Date : 2026-12-19. Branche : `refactor/socket-plan`, au-dessus de `refactor/cable-packages` (PR 55).

## Problème

Une prise est un couple `(position, numéro)`. Ce que fait le numéro (entrée ou sortie, gauche ou droite, quel canal, quelle voie) n'est écrit nulle part : chaque classe le recalcule.

| Calcul | Sens | Où |
|---|---|---|
| `1 - socket` | l'autre prise d'une enceinte ou du lecteur | `SignalPassage`, `SocketChain`, `PlayerSockets` |
| `socket >= OUTPUT_A`, `OUTPUT_A + canal` | sortie d'ampli | `AmpRoutes`, `AmpLoads`, `AmpSockets`, `AmpPower`, `AmplifierBlockEntity`, `SignalPassage` |
| `socket % 2`, `socket / 2`, `socket + 1` | côté et numéro de voie | `MixerRoutes`, `MixPaths`, `MixerSockets` |
| `masterLeft()`, `matrixLeft()`, `auxSocket()`, `isInput()`, `isMaster()` | rôle d'une prise de table | `MixerModel`, puis `MixerRoutes`, `MixPaths`, `MixerSockets`, `RearPlan`, `SocketSpots` |
| `socket == 0 ? LEFT : RIGHT` | côté d'une enceinte | `OutputChannel` |

Trois conséquences :

1. **Le même savoir est recopié.** La traversée d'une enceinte est codée deux fois, dans `SignalPassage` et dans `SocketChain`, et elles ne traitent déjà pas pareil un appareil inconnu. C'est la famille des deux bugs de parcours corrigés dans la PR 45.
2. **Le code se lit mal.** `new Hop(in.pos(), in.socket() / 2, side, …)` ne dit pas qu'il s'agit du numéro de voie.
3. **La suite de la SPEC ne rentre pas.** Les projecteurs et la console lumière ajoutent des prises DMX, les platines des sorties de plus. Avec des numéros nus, `ConnectRules` ne peut pas savoir qu'une prise DMX ne va pas sur une entrée audio.

## Décisions

1. **Chaque prise a un rôle.** Nouveau, dans `core.cable.device` :

   ```java
   public enum Port { PLAYER_OUT, AMP_IN, AMP_OUT, SPEAKER_LINK, VOIE_IN, AUX_OUT, MASTER_OUT, MATRIX_OUT }
   public enum Direction { IN, OUT, THROUGH }   // donnée par Port.direction()
   public enum Side { LEFT, RIGHT, NONE }
   public record SocketRole(Port port, int number, Side side) { }
   ```

   `number` est le canal d'ampli (0 pour A, 1 pour B), le numéro de voie, d'Aux ou de Matrice ; 0 ailleurs. `THROUGH` est le sens des deux prises d'une enceinte, qui sont reliées : on branche sur l'une ou l'autre.

2. **Chaque appareil a un plan de prises.** `SocketPlan` est un `record` qui contient la liste des rôles, rangés par numéro de prise. Il répond à quatre questions :

   | Méthode | Réponse | Remplace |
   |---|---|---|
   | `role(socket)` | le rôle d'une prise | `isInput`, `isMaster`, `% 2`, `/ 2`, `>= OUTPUT_A` |
   | `socket(port, number, side)` | le numéro de la prise qui a ce rôle | `OUTPUT_A + canal`, `masterLeft() + côté`, `auxSocket(aux)` |
   | `sockets(port)` | les numéros des prises d'un rôle | les boucles sur `matrixLeft()` … `sockets()` |
   | `partner(socket)` | l'autre prise de la paire stéréo, ou l'autre prise d'une enceinte | `1 - socket`, `socket + 1` |

   Les plans sont des constantes : `SocketPlan.PLAYER`, `SocketPlan.AMPLIFIER`, `SocketPlan.SPEAKER`, et un plan par `MixerModel`, construit une fois à partir de ses nombres de voies, d'Aux et de Matrices.

3. **Les numéros ne changent pas.** Chaque plan reproduit exactement la numérotation d'aujourd'hui :

   | Appareil | Prises |
   |---|---|
   | Lecteur | 0 sortie gauche, 1 sortie droite |
   | Enceinte | 0 gauche, 1 droite, reliées |
   | Ampli | 0 entrée A, 1 entrée B, 2 sortie A, 3 sortie B |
   | Table analogique | 0-3 voies 1 et 2 (G, D), 4 Aux, 5-6 Master (G, D) |
   | Table numérique | la même chose, puis 7-8 Matrice (G, D) |

   Les numéros sont ceux qu'on enregistre dans le monde et qu'on envoie au client. Il n'y a donc ni migration des sauvegardes ni changement de paquet.

4. **`Device` donne son plan.** `Device.plan()` remplace `Device.sockets()` (le nombre de prises devient `plan().size()`). `TWO_SOCKETS`, `FOUR_SOCKETS` et `Amplifier.OUTPUT_A` disparaissent. `MAX_SOCKETS` reste : c'est le plafond des codecs.

5. **`MixerModel` garde les règles de table, pas la numérotation.** `masterLeft`, `matrixLeft`, `auxSocket`, `isInput` et `isMaster` disparaissent au profit du plan. `active(socket, master)` reste dans `MixerModel`, réécrite avec les rôles : sur le bloc Master, les sorties Master sont actives et la dernière voie ne l'est pas ; sur les autres blocs, l'inverse.

6. **Une seule traversée d'enceinte.** `SignalPassage` et `SocketChain` passent tous deux par `plan.partner(socket)`. Le cas de l'appareil inconnu garde le comportement actuel de chacun (le signal traverse, la popup s'arrête), mais il est écrit dans une Javadoc et un test pour qu'on ne le découvre plus par hasard.

7. **Les consommateurs lisent le rôle.**

   | Classe | Avant | Après |
   |---|---|---|
   | `AmpRoutes` | `socket >= OUTPUT_A`, `OUTPUT_A + canal` | `role.port() == AMP_IN`, `socket(AMP_OUT, canal, NONE)` |
   | `MixerRoutes` | `isInput`, `% 2`, `socket + 1`, boucles sur les numéros | `role`, `partner`, `sockets(AUX_OUT)`, `sockets(MATRIX_OUT)` |
   | `MixPaths` | `/ 2`, `% 2`, comparaison avec `masterLeft()` | `role.number()`, `role.side()`, `HopOut.of(role)` |
   | `SignalPassage` | `1 - socket`, `>= OUTPUT_A` | `partner`, `role.port().direction() == OUT` |
   | `AmpLoads`, `AmpSockets`, `AmpPower`, `AmplifierBlockEntity` | `OUTPUT_A + canal` | `SocketPlan.AMPLIFIER.socket(AMP_OUT, canal, NONE)` |
   | `MixerSockets`, `RearPlan` | arithmétique sur `masterLeft()`… | `role`, `socket(…)` |
   | `PlayerSockets`, `SocketChain` | `1 - socket` | `partner` |
   | `OutputChannel` | `socket == 0 ? LEFT : RIGHT` | `role.side()` |

## Ce qui reste en place

- `SocketRef(pos, socket)` reste un numéro : c'est ce qu'on enregistre et ce qu'on envoie. Le rôle se lit dans le plan de l'appareil quand on en a besoin.
- `SocketSpots` garde ses tableaux de positions, rangés par numéro de prise. Un test vérifie qu'il a une position par prise de chaque plan.
- La popup « Prises » côté client ne change pas.

## Hors périmètre

- **Le type de signal** (`AUDIO`, puis `DMX`) : il s'ajoutera à `Port` avec la lumière. Avec le plan, c'est un champ de plus et une ligne dans `ConnectRules`.
- **Refuser un branchement sortie sur sortie ou entrée sur entrée** : aujourd'hui `ConnectRules` l'accepte, et le signal ne passe simplement pas. Le refuser changerait le jeu (nouveau message, traductions) : voir la question ouverte.
- **Ranger les positions des prises dans le plan** : possible plus tard, sans urgence.
- **Renommer « Voie »** en anglais : sujet à part.

## Question ouverte

Une fois le plan en place, faut-il **refuser** au branchement de relier deux sorties ou deux entrées (avec un message « Deux sorties » ou « Deux entrées ») ? C'est un changement de comportement : il irait dans une PR `feat/` à part, après ce refactor.

**Décision (2026-12-20)** : oui. PR `feat/refuse-same-direction` : `ConnectRules` refuse `TWO_OUTPUTS` et `TWO_INPUTS` d'après `Port.direction()`. Les prises d'enceinte (`THROUGH`) se branchent dans les deux sens. Les câbles déjà posés restent en place.

## Tests

- **`SocketPlanTest`** (JUnit, nouveau) :
  - chaque plan a le nombre de prises d'avant (lecteur 2, enceinte 2, ampli 4, table analogique 7, table numérique 9) ;
  - un tableau donne, prise par prise, le rôle attendu de la numérotation actuelle ;
  - `socket(role(s)) == s` pour chaque prise, et `partner` est symétrique ;
  - `MixerModel.active` donne la même table de vérité qu'avant, écrite en dur dans le test.
- **`SocketSpots`** : une position par prise de chaque plan.
- **Le reste ne change pas** : les tests du graphe, du trajet du signal, du mix, des popups et les GameTests passent sans modification. C'est la preuve que le comportement est le même.

## Risques

- **Une prise mal décrite dans un plan** change ce qu'on entend sans faire échouer la compilation. Le tableau prise par prise de `SocketPlanTest` et les tests existants du mix sont là pour ça.
- **Taille** : environ 4 petites classes nouvelles et une quinzaine de fichiers touchés, surtout dans `core.cable.signal` et `core.sockets`.

## Ordre

1. `SocketPlan`, ses rôles et `SocketPlanTest`, avec `Device.plan()` à côté de `sockets()`.
2. Les consommateurs passent au plan, un paquet à la fois, avec les tests verts à chaque étape.
3. On supprime `sockets()`, `OUTPUT_A`, `TWO_SOCKETS`, `FOUR_SOCKETS` et les méthodes de numérotation de `MixerModel`.
4. `./gradlew build` et `./gradlew codeQuality` verts, puis PR `refactor/socket-plan` sur la PR 55.
