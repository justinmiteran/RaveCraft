# Limite de puissance d'un ampli — design

Sous-projet « Gamme d'enceintes et amplification », tranche 2, branche c ([SPEC](../../SPEC.md)). Suite de l'ampli ([2026-12-09-amplifier-design.md](2026-12-09-amplifier-design.md)) et de la popup des prises ([2026-12-10-socket-popup-design.md](2026-12-10-socket-popup-design.md)).

## 1. But

Aujourd'hui, une sortie d'ampli de 400 W porte dix têtes sans conséquence. Après cette branche, chaque canal d'ampli a un budget en watts : les enceintes branchées derrière lui le consomment, d'autant plus que le gain est haut. Au-delà du budget, le son **sature** (il grésille et ne monte plus) ; bien au-delà, la **protection** coupe le canal jusqu'à ce que le joueur éteigne et rallume l'ampli.

Critères de réussite :

- deux têtes caoutchouc (2 × 150 W) sur un ampli compact (400 W) à 0 dB : son normal ;
- trois têtes (450 W) à 0 dB : saturation audible, fond rouge sombre derrière les barres ; à -1 dB : son normal ;
- cinq têtes (750 W) à 0 dB : coupure après 3 secondes, LED rouge clignotante, enceintes muettes « Ampli en protection » ; elles le restent après avoir retiré des têtes, jusqu'à éteindre puis rallumer l'ampli ;
- le joueur comprend la cause sans lire la spec : jauge de charge dans l'écran de l'ampli, badge dans la popup des prises, raison dans le testeur.

## 2. Décisions

| # | Question | Choix |
|---|---|---|
| P1 | Conséquence d'une surcharge | Saturation de 100 à 150 %, puis protection au-delà de 150 % (D) |
| P2 | Calcul de la charge | Somme des watts des enceintes × gain (B) ; l'impédance reste hors champ |
| P3 | Sortie de protection | À la main : éteindre puis rallumer l'ampli (B) |
| P4 | Saturation | Vraie distorsion du son côté client (approche 1), pas un bruit ajouté |

## 3. Le calcul (`core`)

Nouveau package `core.amp` (classes à côté de `AmpModel`, `AmpSettings`, `GainScale`), en Java pur, testé en JUnit.

### 3.1 Demande d'un canal

```
demande (W) = Σ puissance des enceintes qui sonnent derrière ce canal × 10^(gain_dB / 10)
```

- « Derrière ce canal » : les enceintes que `SignalFlow` place sur la sortie du canal, chaîne comprise (`Fed.output`, `Fed.step`). Une enceinte muette pour une autre raison ne compte pas.
- La puissance d'une enceinte est `powerWatts` de son `DeviceProfile`, lu dans les réglages acoustiques (`AcousticSettings.profile(kind)`), donc la même que celle qui règle son volume.
- Un canal au gain `GAIN_OFF` demande 0 W.

### 3.2 Puissance disponible

| Mode | Sortie A | Sortie B |
|---|---|---|
| Stéréo | `watts` (canal A) | `watts` (canal B) |
| Parallèle | `watts` (canal A) | `watts` (canal B) |
| Bridgé | `bridgedWatts` = 2 × `watts` | rien |

`watts` : 400 W pour l'ampli compact, 1 000 W pour l'ampli de tournée (`AmpModel`, inchangé).

### 3.3 Taux et état

`taux = demande / puissance disponible`.

| État | Quand | Son |
|---|---|---|
| `NORMAL` | taux ≤ 1,0 | inchangé |
| `CLIPPING` | 1,0 < taux ≤ 1,5, ou taux > 1,5 depuis moins de 3 s | écrêté (§ 5) |
| `PROTECTED` | taux > 1,5 pendant 3 s d'affilée | canal coupé |

- Les seuils sont des constantes nommées : `CLIP_RATIO = 1.0`, `TRIP_RATIO = 1.5`, `TRIP_SECONDS = 3`.
- La décision (taux, état visé) est une fonction pure : `PowerLoad.of(...)` → taux et état sans le temps ; le compte à rebours est un petit objet `TripTimer` qui reçoit les ticks et dit quand déclencher. Tous deux testés.

## 4. La protection (serveur)

- **Pas de scan par tick.** Le taux de chaque canal est recalculé seulement quand le flux change : câble posé ou retiré, enceinte posée ou cassée, gain, mode, marche/arrêt, réglages acoustiques. Il est gardé en mémoire par ampli.
- **Compte à rebours.** Un ampli dont un canal est au-dessus de `TRIP_RATIO` s'inscrit auprès d'un petit service de ticks (un seul par serveur) ; il s'en retire dès que le taux redescend. Seuls ces amplis sont visités à chaque tick.
- **Déclenchement.** Après `TRIP_SECONDS` d'affilée, le canal passe `PROTECTED`. En bridgé, la sortie A, donc tout l'ampli.
- **Effet.** Les enceintes derrière un canal protégé sont muettes avec la nouvelle raison `Mute.PROTECTED` (« Ampli en protection »). Le canal ne demande plus rien tant qu'il est protégé.
- **Sortie.** L'état protégé est **sauvegardé** avec le bloc. Seul un passage arrêt → marche de l'ampli (écran de l'ampli) le remet à zéro ; s'il est toujours en surcharge, le compte à rebours repart.
- **Bloc.** Nouvel état de bloc `load_a` et `load_b` (`normal`, `clipping`, `protected`) pour les LED de façade.

## 5. Le son (client)

- `StreamOutputsPayload.Output` gagne un champ `drive` (float) : le taux du canal qui alimente l'enceinte, 0 pour une enceinte active branchée au lecteur.
- `RenderOutput` applique, après l'égaliseur, un écrêtage doux quand `drive > 1` : le signal est poussé fort (`1 + 12 × (drive − 1)`, soit ×2,2 à 10 % de surcharge) puis passé dans une courbe douce (tanh), mise à l'échelle pour que la pleine échelle reste la pleine échelle : les passages calmes remontent et les crêtes s'écrasent, ce qui s'entend dès la zone orange. Plus `drive` est grand, plus ça grésille.
- La courbe d'écrêtage est une fonction pure dans `core.acoustics` (testée : identité à `drive ≤ 1`, sortie bornée, distorsion croissante).

## 6. Ce qu'on voit

- **Façade de l'ampli** : l'afficheur de chaque canal prend un fond rouge sombre derrière ses barres en `CLIPPING` et clignote en rouge en `PROTECTED` (textures `_clip` et `_protect` des LED, générées dans `gen_textures.py`).
- **Écran de l'ampli** : sous chaque fader, une jauge de charge « 320 / 400 W », verte jusqu'à 100 %, orange jusqu'à 150 %, rouge au-delà ; en protection, la jauge affiche « Protection » et le bouton marche/arrêt clignote. La demande et la puissance de chaque canal sont ajoutées aux données synchronisées de l'ampli (`AmplifierBlockEntity.getUpdateTag`), renvoyées seulement quand elles changent.
- **Popup des prises** : nouvelle alerte `SocketWarning.OVERLOAD` (sortie en saturation) et `SocketWarning.PROTECTED` (sortie coupée) sur la sortie d'ampli ; l'infobulle donne « Charge : 450 / 400 W ». `SocketLine.MAX_WARNINGS` suit le nombre d'alertes (`SocketWarning.values().length`).
- **Testeur** : la raison `Mute.PROTECTED` s'affiche en rouge comme les autres raisons ; l'ampli en protection est entouré de rouge.
- **Traductions** en anglais et en français pour chaque nouveau texte.

## 7. Compatibilité

- Les mondes existants : un ampli chargé sans état de protection est `NORMAL`.
- Un système déjà au-delà de 150 % dans un monde existant se coupera 3 s après le chargement. À noter dans les notes de version `v0.3.0` avec la note sur les têtes passives.

## 8. Tests

- JUnit : `PowerLoadTest` (somme, gain en dB, `GAIN_OFF`, bridgé, enceintes muettes ignorées, seuils), `TripTimerTest` (3 s d'affilée, remise à zéro quand ça redescend, pas de déclenchement à 1,5 pile), `SoftClipTest`, payload `drive` (aller-retour du codec), alertes de prises.
- GameTests : trois têtes sur un ampli compact donnent `CLIPPING` ; cinq têtes donnent `PROTECTED` après 60 ticks et `Mute.PROTECTED` ; arrêt puis marche remet à `NORMAL` après avoir retiré deux têtes ; l'état protégé survit à une sauvegarde et un rechargement.

Vérification en jeu par l'utilisateur : les quatre cas du § 1, à l'oreille et à l'écran.

## 9. Hors champ

Impédance en ohms, chaleur et temps de refroidissement, dégâts aux enceintes, limiteur intégré, consommation électrique, câbles de puissance séparés.
