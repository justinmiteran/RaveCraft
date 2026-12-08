# Stéréo — conception

PR `feat/stereo`, dernière étape de la tranche 1 « Enceintes reliées » ([SPEC.md](../../SPEC.md), § 11). Cette spec précise la § 11 de [2026-11-25-linked-speakers-design.md](2026-11-25-linked-speakers-design.md) et la remplace là où elles diffèrent.

## 1. But

Un lecteur multimédia peut jouer un morceau en stéréo : la chaîne d'enceintes branchée sur sa prise gauche joue le canal gauche, celle de la prise droite le canal droit. Le joueur entend la stéréo en se plaçant entre les deux chaînes. Les enceintes autonomes (portable, de soirée) ne changent pas.

Réussi quand, en jeu, un morceau test dont un instrument n'est qu'à gauche ne s'entend que du côté de la chaîne gauche, que le mono rend le même son qu'aujourd'hui, et que changer de mode en cours de morceau ne coupe pas plus d'une seconde.

## 2. Décisions

| # | Décision | Écarté |
|---|---|---|
| S1 | Un seul flux Opus stéréo par session, chaque client le sépare par enceinte (reste fidèle à D8) | Deux flux mono, un par canal |
| S2 | En stéréo, une enceinte joue le canal de sa prise, **même si l'autre prise est vide** : il manque alors la moitié du morceau, comme sur une vraie console | Retour automatique au mono quand une seule prise est utilisée |
| S3 | Un caisson de basses joue toujours la somme G + D, quelle que soit sa prise : sous 100 Hz l'oreille ne localise pas le son et la basse d'un mixage est au centre | Caisson qui suit le canal de sa prise |
| S4 | Chaque enceinte reste une source OpenAL **mono** placée dans le monde ; les filtres (directivité, occlusion, réverbération) restent mono | Sources stéréo OpenAL, qui ne sont pas spatialisées |
| S5 | Prise 0 = gauche, prise 1 = droite, vues de face : face au lecteur, la prise gauche est à gauche (à droite quand on regarde l'arrière) | Sens choisi par le joueur |
| S6 | Les repères gauche et droite visibles sont **traduits** quand ils sont du texte, et **sans texte** quand ils sont peints sur un modèle | Lettres G et D dans une texture |
| S7 | Mono par défaut ; en mono rien ne change par rapport à aujourd'hui (Opus mono, 64 kbit/s) | Stéréo par défaut |
| S8 | Ouvert à plus de deux canaux sans les construire : le mode est un enum de dispositions (`ChannelLayout`), le paquet porte un nombre de canaux, le codec et la séparation des canaux prennent un nombre de canaux. Seuls `MONO` et `STEREO` existent dans cette PR (§ 8) | Booléen `stereo` et classes écrites pour deux canaux ; 5.1 dès maintenant |

## 3. Ce que voit le joueur

### 3.1 Écran du lecteur

- Un bouton **Mono / Stéréo** à côté des réglages de lecture. Il n'existe que sur le lecteur, pas sur les enceintes portable et de soirée.
- Le mode est une disposition de canaux (`ChannelLayout` : `MONO`, `STEREO`), enregistrée dans les réglages du lecteur (`SpeakerSettings`, composant `SpeakerData`) par son identifiant texte (`mono`, `stereo`) ; un identifiant inconnu se lit `MONO` : il reste dans l'objet quand on casse le lecteur et revient quand on le repose. Défaut : mono.
- Le bouton a une infobulle traduite (« Joue le canal gauche sur la prise gauche et le canal droit sur la prise droite. »).
- Changer de mode pendant un morceau le reprend à la même position, en moins d'une seconde. À l'arrêt, le mode s'applique au prochain morceau.
- Tout joueur qui peut ouvrir l'écran peut changer le mode, comme le volume (contrôle ouvert à tous, voir SPEC « Prévu plus tard »).

### 3.2 Repères des prises

- L'arrière du lecteur montre quelle prise est la gauche et laquelle est la droite, sans texte (S6). Le repère est choisi parmi **4 maquettes rendues** avant d'être codé (par exemple un point bleu et un point orange aux couleurs du testeur de réseau, ou une forme différente par prise). Le modèle et la texture restent ceux du lecteur, retouchés.
- Infobulle de l'objet lecteur, avec Maj : une ligne traduite rappelle « Prise gauche : canal gauche · Prise droite : canal droit ».

### 3.3 Testeur de réseau

- Couleurs : sortie gauche en orange, sortie droite en bleu (inversées par rapport au testeur d'avant la stéréo, pour suivre les points peints à l'arrière du lecteur), lecteur en ivoire.
- Les étiquettes « 1 » et « 2 » deviennent des clés de traduction : « G » et « D » en français, « L » et « R » en anglais. Les étiquettes combinées (« 1·2 », prise puis rang dans la chaîne) suivent : « G·2 » est la deuxième enceinte de la prise gauche, « L·2 » en anglais.
- Le résumé au-dessus de la barre d'objets indique le mode du lecteur (« Mono » ou « Stéréo », traduit).

## 4. Le son

### 4.1 Canal d'une sortie

Chaque sortie d'une session a un **canal** : `LEFT`, `RIGHT` ou `BOTH` (moyenne de tous les canaux du flux). Une disposition future ajoutera ses canaux à l'enum (`CENTER`, `LFE`…) et ses lignes à la règle. Règle, en Java pur (`core.speaker.OutputChannel`, qui donne aussi l'indice du canal dans une disposition) :

| Mode du lecteur | Enceinte | Canal |
|---|---|---|
| Mono | toutes | `BOTH` |
| Stéréo | tête sur la prise 0 | `LEFT` |
| Stéréo | tête sur la prise 1 | `RIGHT` |
| Stéréo | caisson (`*_SUB`), prise 0 ou 1 | `BOTH` |
| — | enceinte autonome (portable, de soirée) | `BOTH` |

La prise d'une enceinte est celle du lecteur dont part sa chaîne, déjà connue du graphe de câbles.

### 4.2 Émission

- Le décodage local ne réduit plus le morceau en mono : il le met dans la disposition du lecteur (deux canaux en stéréo). Un fichier mono est copié sur les deux canaux. Un fichier à plus de deux canaux (5.1…) est réduit comme aujourd'hui à la moyenne de tous ses canaux (`Pcm16.downmixToMono`), puis copié sur les deux : l'ordre de ses canaux varie selon le format, le deviner placerait mal les voix.
- Un seul encodeur et un seul décodeur Opus (`OpusEncoderN`, `OpusDecoderN`) prennent le nombre de canaux (1 ou 2 ; Opus en accepte deux au plus sans « multistream »). Ils remplacent `OpusMonoEncoder` et `OpusMonoDecoder`.
- Le débit dépend de la disposition (`ChannelLayout.bitrate()`) : mono 64 kbit/s (`StreamFormat.BITRATE`, comme aujourd'hui), stéréo 96 kbit/s. Trames de 20 ms, au plus `MAX_FRAME_BYTES` (380) octets.
- Débit : 96 kbit/s font 12 000 octets/s ; le plafond par session (`RATE_BYTES_PER_SECOND`, 25 000) et la rafale (`RATE_BURST_BYTES`, 40 000) ne changent pas.
- Changer de mode : l'émetteur recrée son encodeur et reprend le morceau à la position jouée, comme après un saut dans la barre de progression.

### 4.3 Réseau

- Chaque bloc audio porte son **nombre de canaux** (un octet dans le paquet existant), pour que le client règle son décodeur sans deviner. Le client refuse un bloc dont le nombre de canaux n'est pas 1 ou 2, comme tout paquet invalide.
- `StreamOutputsPayload.Output` gagne le canal de la sortie (§ 4.1). Le serveur renvoie les sorties quand le mode change, comme quand un câble change.
- Le mode est envoyé avec les autres réglages du lecteur.

### 4.4 Rendu chez le client

- Le lecteur de flux décode chaque bloc avec son nombre de canaux et garde des blocs de PCM 16 bits entrelacés, avec ce nombre.
- Chaque sortie prend son canal par son indice dans la disposition (`LEFT` = 0, `RIGHT` = 1), ou `BOTH`, la moyenne de tous les canaux. Le résultat est le PCM mono que reçoivent aujourd'hui les filtres de la sortie : rien ne change en aval (S4).
- Un flux mono donne G = D : toutes les sorties jouent le même son, quel que soit leur canal.
- Groupes (§ 9 de la spec des enceintes reliées) : deux enceintes ne forment un groupe que si elles ont le même canal. Une tête gauche et une tête droite collées restent deux sources.
- Synchronisation : toutes les sorties d'une session lisent le même bloc au même décalage, comme aujourd'hui ; le canal ne change rien à l'horloge.

## 5. Découpage du code

| Unité | Rôle | Package |
|---|---|---|
| `ChannelLayout` | enum `MONO`, `STEREO` : nombre de canaux, débit, identifiant texte | `core.speaker` |
| `OutputChannel` | enum `LEFT`, `RIGHT`, `BOTH`, la règle du § 4.1 et l'indice d'un canal dans une disposition | `core.speaker` |
| `ChannelSplit` | prend le canal d'indice `i` ou la moyenne dans du PCM entrelacé à `n` canaux | `core.audio` |
| `OpusEncoderN`, `OpusDecoderN` | encodeur et décodeur à 1 ou 2 canaux, remplacent les versions mono | `core.audio.opus` |
| `SpeakerSettings` | gagne `layout` (`ChannelLayout`, défaut `MONO`) et son codec | `core.speaker`, `component` |
| `StreamOutputsNotice.Output`, `StreamOutputsPayload.Output` | gagnent `OutputChannel` | `world.audio`, `network.payload` |
| écran du lecteur, testeur | bouton, infobulles, étiquettes traduites | `client` |

Les classes existantes qui deviennent trop grosses (règles de `codeQuality`) se découpent par responsabilité, pas par ligne.

## 6. Tests

JUnit (`core`) :
- `ChannelLayoutTest` : nombre de canaux, débit, identifiant texte aller-retour, identifiant inconnu lu `MONO`.
- `OutputChannelTest` : chaque ligne du tableau du § 4.1.
- `ChannelSplitTest` : canal d'indice 0 et 1 à deux canaux, moyenne à 1 et 2 canaux ; moyenne sans dépassement à ±32767.
- `OpusCodecTest` (remplace `OpusMonoCodecTest`) : l'aller-retour mono reste celui d'aujourd'hui ; en stéréo, un aller-retour garde deux canaux distincts ; un signal identique des deux côtés revient identique à la précision d'Opus.
- Décodage : un WAV mono donne deux canaux égaux ; un WAV stéréo garde ses deux canaux.

GameTests :
- Le mode est enregistré, et survit à la casse puis à la pose du lecteur.
- Les sorties d'un lecteur en stéréo : tête prise 0 `LEFT`, tête prise 1 `RIGHT`, caisson `BOTH` ; en mono, toutes `BOTH`.
- Changer de mode renvoie les sorties.

En jeu (`runClient`) :
- Un morceau test avec un son seulement à gauche, puis seulement à droite : deux chaînes, une par prise.
- Une seule chaîne branchée en stéréo : elle ne joue que son canal.
- Un caisson sur chaque prise : les deux jouent toute la basse.
- Changer de mode en cours de morceau : reprise à la même position, coupure de moins d'une seconde.
- Testeur de réseau en français et en anglais : « G·2 » et « L·2 ».

## 7. Hors sujet

- Balance et largeur stéréo réglables.
- Stéréo sur les enceintes autonomes.
- Retard dû à la distance entre les deux chaînes (déjà écarté pour le mono : il ferait entendre un écho).

## 8. Vers le 5.1 (hors de cette PR)

Ce que la conception laisse prêt, et ce qu'un home cinéma demandera dans sa propre spec :
- Prêt : `ChannelLayout` reçoit `SURROUND_5_1`, `OutputChannel` ses canaux (`CENTER`, `LFE`, `SIDE_LEFT`…) et leurs lignes de règle ; le paquet porte déjà un nombre de canaux ; la séparation des canaux et le rendu par sortie mono ne changent pas. Le caisson joue alors le canal `LFE` au lieu de `BOTH`.
- À faire : un appareil à six sorties (le lecteur n'a que deux prises) ; Opus « multistream » au-delà de deux canaux, dont la présence dans Concentus n'est pas vérifiée ; un plafond de débit relevé (environ 256 kbit/s pour 6 canaux, au-delà des 200 kbit/s actuels) ; la lecture de l'ordre des canaux propre à chaque format (WAV, FLAC, Ogg) au lieu de la moyenne.
