# RaveCraft — cahier des charges

> Document de vision : il décrit **le but et la structure** du mod. Les choix techniques seront faits au moment où chaque partie sera développée, dans une spec dédiée (`docs/superpowers/specs/`).
>
> Légende : ✅ demandé ou retenu · 💡 proposition à valider · ⏳ retenu, mais plus tard · 🤔 idée à étudier, pas sûre · ❓ question ouverte.

---

## 1. Vision

RaveCraft apporte dans Minecraft **du vrai matériel de sonorisation, de DJ et d'éclairage, fonctionnel et simulé de façon réaliste** : enceintes, platines DJ, tables de mixage, projecteurs, consoles lumière…

Le joueur commence avec une simple enceinte portable qui lit sa musique, puis il progresse jusqu'à monter de vrais systèmes : club, salle de spectacle, festival, soundsystem de rave.

## 2. Principes fondateurs

1. ✅ **Réel et utilisable.** Chaque élément fonctionne réellement en jeu : il joue de la vraie musique, mixe, éclaire. Ce n'est pas de la décoration.
2. ✅ **Simulation réaliste du son, de la technique et de la lumière.** Le comportement s'inspire de la réalité : puissance, portée, câblage, chaîne de signal.
3. ✅ **Plusieurs modèles par type d'élément, chacun avec sa puissance**, comme dans la réalité. Cela vaut pour tous les éléments : enceintes, amplis, platines, projecteurs, consoles…
4. ✅ **Une vraie progression d'accès en jeu.** On commence petit (enceinte portable) et on débloque le matériel professionnel au fil de la partie.
5. ✅ **Chaque élément a sa recette.** Les recettes seront définies plus tard, au cas par cas.
6. ✅ **Des matériaux propres au mod.** Les recettes peuvent demander des matériaux qui n'existent pas dans Minecraft et que RaveCraft ajoute.
7. ✅ **Ouvert sur le monde réel**, à terme : musique du PC (clé USB, playlists), plateformes de streaming, platine DJ physique branchée au PC.

## 3. Familles d'éléments

### 3.1 Sources sonores (lecture)
- ✅ **Enceinte portable** : le point d'entrée. Elle lit des playlists et permet de passer d'une musique à l'autre.
- ✅ **Soundbox** : deuxième enceinte portable, plus grosse et plus puissante que la première. Prévue à la fin du socle audio, avant la première version (`v0.1.0`). Elle peut être **tenue en main ou portée sur le dos**, compatible avec les mods qui ajoutent un emplacement de sac à dos.
- ✅ **Clé USB** : objet qui contient de la musique et qu'on insère dans un lecteur ou une platine, comme un DJ.
- ✅ **Playlists** : charger une playlist de musiques.
- ✅ **Plateformes de streaming** (Spotify, Deezer…) : connexion prévue plus tard.
- 💡 Lecteurs intermédiaires (chaîne hi-fi, lecteur de salon) entre l'enceinte portable et le matériel DJ.

### 3.2 Matériel DJ
- ✅ **Platines DJ** (plusieurs modèles).
- ✅ **Lecture depuis une clé USB**, comme un vrai DJ.
- 💡 **Table de mixage DJ** : mélange de plusieurs platines (crossfader, égaliseur, volume par voie).
- ✅ **Compatibilité future avec une vraie platine DJ branchée sur le PC**, pour mixer en jeu avec un contrôleur physique.

### 3.3 Diffusion du son (enceintes et amplification)
- ✅ **Plusieurs modèles d'enceintes**, chacun avec sa puissance.
- ✅ **Systèmes complexes** :
  - salle de spectacle ;
  - club ;
  - festival, avec des **blocs d'enceintes** (assemblages de plusieurs enceintes) ;
  - **soundsystem de rave** (murs d'enceintes empilées).
- 💡 Distinguer les rôles comme en vrai : enceintes large bande, subwoofers (basses), têtes (aigus), retours de scène.
- 💡 Amplificateurs séparés pour le matériel professionnel, avec une puissance qui limite ce qu'on peut alimenter.
- ⏳ **Home cinéma**.

### 3.4 Lumière
- ✅ **Projecteurs** (plusieurs modèles, chacun avec sa puissance).
- ✅ **Consoles lumière** pour piloter les projecteurs.
- 💡 Types de projecteurs inspirés du réel : PAR, lyres (têtes mobiles), lasers, stroboscopes, machines à fumée.
- ✅ Simulation lumière réaliste.

### 3.5 Connexions et câblage
- 💡 Câbles pour relier les éléments entre eux, comme une vraie chaîne : source → table de mixage → amplis → enceintes, et console → projecteurs.

### 3.6 Consoles de mix et de lumière : physiques ou logicielles

✅ Les consoles de mix (DJ) et les consoles lumière peuvent être pilotées de plusieurs façons, au choix du joueur :

| Mode | Description | Statut |
|---|---|---|
| **Console physique en jeu** | Un bloc avec lequel on interagit directement dans le monde : faders, boutons, potards sur le bloc lui-même | ✅ |
| **Logiciel en jeu (le nôtre)** | Une interface logicielle propre au mod, ouverte en jeu (par exemple sur un ordinateur ou une tablette en jeu), qui imite un vrai logiciel de mix ou de lumière | ✅ |
| **Logiciel réel existant** | Piloter le matériel en jeu depuis un vrai logiciel installé sur le PC : logiciel DJ pour le mix, logiciel d'éclairage pour la lumière | ✅ 🤔 faisabilité à étudier |
| **Matériel réel** | Une vraie platine ou console branchée sur le PC (voir 3.2 et section 6) | ✅ ⏳ |

🤔 **À étudier** pour les logiciels réels, avant toute décision :
- le **fonctionnement technique réel** de ces logiciels : comment ils communiquent avec le matériel dans la réalité, ce qu'ils envoient et reçoivent ;
- la **possibilité technique** de les relier au jeu, et à quel niveau (commandes seulement, ou aussi le son et l'état des lumières) ;
- 💡 pistes à regarder : les protocoles standards du métier, MIDI et HID pour les contrôleurs DJ, DMX sur réseau (Art-Net, sACN) pour la lumière, OSC pour le pilotage à distance, synchronisation de tempo entre logiciels ;
- 💡 logiciels à regarder : côté DJ, des logiciels gratuits ou open source comme Mixxx, et les logiciels du commerce les plus répandus ; côté lumière, QLC+ (open source) et les versions PC des consoles professionnelles ;
- les conditions de licence et d'utilisation de chaque logiciel.

Objectif : qu'un DJ ou un éclairagiste puisse utiliser **les mêmes outils et réflexes qu'en vrai**, tout en gardant des consoles **100 % en jeu** pour les joueurs qui n'ont rien d'autre que Minecraft.

### 3.7 Matériaux et composants
- ✅ Nouveaux matériaux ajoutés par le mod et utilisés dans les recettes.
- ✅ Matières premières : schiste bitumineux (bitume), minerai de néodyme des abîmes, silicium tiré du quartz ; famille du schiste en blocs de construction.
- ✅ Quatre machines alimentées à la redstone, chacune pour un seul geste : bobineuse, magnétiseur, graveuse, extrudeuse (avec ses moules, fabriqués à partir d'un moule vierge).
- ✅ Composants de deux paliers, assemblés à la table de craft : palier 1 (fil de cuivre, bobine mobile, aimant en fer, membrane, feuille et boîtier en plastique, plaque de circuit, circuit simple, haut-parleur simple) et palier 2 (aimant en néodyme, membrane renforcée, puce, carte d'amplification, haut-parleur de grave).
- ✅ Recettes définitives des enceintes : l'enceinte portable avec deux haut-parleurs simples, l'enceinte de soirée avec un haut-parleur de grave et une carte d'amplification autour d'une enceinte portable.
- ✅ Infobulle « Pour l'extrudeuse » sur les moules.
- 💡 Plus tard : LED, câbles et autres composants des paliers suivants.

## 4. Progression en jeu

✅ Une vraie progression d'accès : de l'enceinte portable jusqu'aux systèmes de festival et de rave.

💡 Paliers proposés (à valider et à ajuster) :

| Palier | Thème | Exemples d'éléments | Usage |
|---|---|---|---|
| 1 | **Nomade** | Enceinte portable, clé USB | Écouter sa musique n'importe où |
| 2 | **Maison / soirée** | Enceintes plus puissantes, premier lecteur, premières lumières | Animer une base ou une petite fête |
| 3 | **Club** | Platines DJ, table de mixage, sono de club, console lumière | Mixer devant d'autres joueurs |
| 4 | **Salle de spectacle** | Blocs d'enceintes, amplis, projecteurs pro | Concerts et grandes salles |
| 5 | **Festival / Rave** | Murs d'enceintes, soundsystem, gros éclairage | Événements géants en plein air |

Chaque palier demande des matériaux et composants plus avancés que le précédent.

## 5. Caractéristiques des éléments

✅ Chaque modèle a sa puissance, comme dans la réalité. Ses valeurs principales s'affichent dans l'infobulle de l'objet, et le détail en maintenant Maj (prévu pour `v0.1.0`, étape 5).

💡 Caractéristiques possibles (lesquelles garder, à décider) :
- **Enceintes** : puissance, portée, qualité, plage de fréquences (basses, médiums, aigus).
- **Amplis** : puissance de sortie, nombre de sorties.
- **Platines et lecteurs** : sources acceptées (clé USB, playlist, streaming), fonctions DJ.
- **Projecteurs** : intensité, portée, couleurs, mouvements, effets.
- **Consoles** : nombre de voies ou de projecteurs pilotables.

## 6. Ouverture sur le monde réel (à terme)

- ✅ Lire la musique du PC (clé USB, playlists).
- ✅ Se connecter aux plateformes de streaming (Spotify, Deezer…).
- ✅ Brancher une vraie platine DJ sur le PC et l'utiliser en jeu.
- ✅ Piloter le mix et la lumière depuis de vrais logiciels existants (logiciel DJ, logiciel d'éclairage), selon la faisabilité. Voir 3.6.

## 7. Fonctionnalités complémentaires

### 7.1 Son et ambiance
- ✅ **Réverbération selon le lieu** : le son change selon l'endroit (grotte, salle fermée, plein air). Fait partie de la simulation réaliste.
- 🤔 **Des basses qui se sentent** : légère vibration de l'écran et particules près des subwoofers à fort volume.
- ✅ **Effets de scène** : machines à fumée, canons à confettis, jets de CO2, pyrotechnie.
- ⏳ **Murs LED et écrans** qui affichent des visuels synchronisés avec la musique.

### 7.2 Réalisme technique
- 🤔 **Surcharge** : une enceinte trop poussée sature, chauffe, voire grille ; il faut l'ampli adapté. À condition que ce ne soit pas trop bloquant pour les joueurs ; sinon, **désactivable en option**.
- 🤔 **Énergie** : groupe électrogène pour les festivals en pleine nature, consommation par appareil.
- ✅ **Casque DJ** pour pré-écouter le morceau suivant (cue), comme en vrai.
- ✅ **Structures de scène** : ponts lumière (truss), praticables, scènes modulaires pour accrocher les projecteurs.

### 7.3 Création et diffusion
- ✅ **Micro** pour parler ou chanter dans la sono.
- ⏳ **Radio FM** : un émetteur diffuse le mix, les joueurs l'écoutent sur des radios portables partout dans le monde. Idéal en multijoueur.
- ⏳🤔 **Production musicale** : boîte à rythmes, synthé, séquenceur pour créer de la musique en jeu. Bien plus tard, à voir.

### 7.4 Intégration Minecraft
- ✅ **Progrès (advancements) et livre-guide** qui accompagnent la progression par paliers. **Important** ; leur contenu sera choisi plus tard.
- 🤔 **Redstone** : déclencher les lumières, lire le niveau sonore avec un comparateur, voire servir à l'alimentation électrique. Selon la faisabilité technique.
- 🤔 **Compatibilité avec les disques vanilla** dans les lecteurs du mod. Selon la faisabilité technique.

## 8. Contraintes

- Performance : aucun scan par tick ; données dérivées invalidées sur événement.
- Multijoueur : le serveur fait autorité ; paquets plafonnés et à fréquence limitée.
- Accessibilité : les mécaniques punitives (surcharge, énergie…) ne doivent pas rendre le jeu pénible ; prévoir des options pour les désactiver.

## 9. Questions ouvertes

À trancher quand la partie concernée sera développée :

- ❓ **Multijoueur** : les autres joueurs doivent-ils entendre la musique du DJ ? Si oui, comment leur faire parvenir les fichiers ou le flux ?
- ❓ **Streaming** : les conditions d'utilisation des API de Spotify, Deezer… autorisent-elles la lecture dans un jeu ? À vérifier avant de s'engager.
- ❓ **Énergie** : le matériel doit-il être alimenté (électricité, groupe électrogène, redstone) ? Voir 7.2 et 7.4. (La redstone n'est pour l'instant qu'un carburant de machine.)
- ❓ **Surcharge** : quel niveau de punition, et quelle option pour la désactiver ? Voir 7.2.
- ❓ **Logiciels réels** : quels logiciels DJ et lumière peut-on relier au jeu, par quel moyen, et sous quelles licences ? Voir 3.6.
- ❓ **Synchronisation son ↔ lumière** : les lumières réagissent-elles automatiquement à la musique (BPM, basses) ?
- ❓ **Niveau de réalisme** : jusqu'où pousser la simulation (atténuation avec la distance, obstacles, saturation, phase entre enceintes…) ?
- ✅ **Obtention des matériaux** : les deux. Nouveaux minerais (schiste bitumineux, néodyme) et transformation de matériaux vanilla (silicium tiré du quartz, cuivre, fer, redstone, papier). Voir la spec des matériaux.
- ❓ **Recettes** : définies élément par élément, au moment de leur développement.

## 10. Découpage en sous-projets

Chaque sous-projet aura sa propre spec, son plan et sa réalisation. L'ordre reste à décider.

| Sous-projet | Contenu |
|---|---|
| Socle audio | Lire de la musique (clé USB, playlists) et la diffuser par une enceinte ; démarre avec l'enceinte portable |
| Matériaux et composants | Nouveaux matériaux, composants, recettes |
| Gamme d'enceintes et amplification | Modèles et puissances, systèmes complexes, blocs d'enceintes, soundsystem |
| Matériel DJ | Platines, table de mixage, lecture de clé USB |
| Lumière | Projecteurs, consoles, câblage |
| Synchronisation son ↔ lumière | Les lumières réagissent à la musique |
| Streaming | Connexion aux plateformes |
| Platine physique | Contrôleur DJ réel branché sur le PC |
| Logiciels en jeu | Nos propres interfaces de mix et de lumière, ouvertes en jeu |
| Logiciels réels | Étude puis liaison avec de vrais logiciels DJ et lumière |
| Effets et structures de scène | Fumée, confettis, CO2, pyrotechnie, truss, praticables, scènes modulaires |
| Micro et casque DJ | Voix dans la sono, pré-écoute (cue) |
| Progrès et livre-guide | Advancements et guide qui suivent les paliers |
| Plus tard | Home cinéma, murs LED, radio FM, production musicale |

## 11. Étapes

- [x] Vision et structure du mod (ce document)
- [x] Initialisation du projet (`ravecraft`, package `com.ravecraft.mod`)
- [x] Choisir le premier sous-projet : **Socle audio** (enceinte portable)
- [x] Socle audio : spec ([2026-11-17-audio-core-design.md](superpowers/specs/2026-11-17-audio-core-design.md)), plan, réalisation, release `v0.1.0`
  - [x] Étape 1/6 (PR `feat/portable-speaker`, plan [2026-11-17-portable-speaker.md](superpowers/plans/2026-11-17-portable-speaker.md)) : enceinte portable posable et transportable, avec identité persistante, état marche/arrêt, volume mémorisé (réglage à venir avec l'interface). Modèle en tonneau à poignée, tissu teintable comme l'armure en cuir (noir par défaut, couleur conservée quand on la casse). Recette **provisoire** vanilla `FFF / NRN / FFF` (lingot de fer, bloc musical, redstone), à remplacer par le sous-projet « Matériaux et composants ». Icône 2D dans l’inventaire, LED qui suit l’état marche/arrêt. Étanche : elle se pose dans l’eau sans la chasser (waterlog), et l’eau reste quand on la casse (PR `feat/waterlogged-speaker`). (vérifié en jeu)
  - [x] Étape 2/6 (PR `feat/local-playback`, plan [2026-11-17-local-playback.md](superpowers/plans/2026-11-17-local-playback.md)) : lecture de fichiers du PC sur l’enceinte, pour le joueur local seulement (le relais vers les autres joueurs est l’étape 3). Formats MP3, OGG, FLAC, WAV et playlists `.m3u`/`.m3u8`, convertis en mono 16 bits pour être spatialisés (catégorie *Juke-box/Blocs musicaux*, atténuation linéaire sur 16 blocs). Clic droit : écran minimal pour parcourir le PC et lancer une piste, un dossier ou une playlist ; **accroupi + clic droit** allume ou éteint l’enceinte. La musique s’arrête si l’enceinte est cassée ou éteinte, ou en quittant le monde ; un fichier illisible est sauté. (vérifié en jeu)
  - [x] Étape 3a/6 (PR `feat/audio-relay`, plan [2026-11-17-audio-relay.md](superpowers/plans/2026-11-17-audio-relay.md)) : relais du son vers les joueurs proches. Le joueur qui lance la lecture encode sa file locale en Opus mono 48 kHz (~64 kb/s, Concentus) et l’envoie au serveur par paquets de 100 ms, avec 2,5 s d’avance au plus ; le serveur n’accepte que le propriétaire de la session, limite le débit (25 ko/s) et relaie aux joueurs qui suivent le chunk à 24 blocs ou moins. Chaque client joue le flux avec un tampon de gigue d’1 s ; une nouvelle lecture remplace la précédente, la fin naturelle d’une piste laisse finir le tampon. Le son s’arrête si l’enceinte est cassée ou éteinte, ou si l’émetteur se déconnecte. (vérifié en jeu, solo et multijoueur)
  - [x] Étape 3b/6 (PR `feat/shared-queue`, plan [2026-11-17-shared-queue.md](superpowers/plans/2026-11-17-shared-queue.md)) : file partagée par enceinte, tenue par le serveur et conservée avec l’enceinte (y compris dans l’objet quand on la casse). Chacun ajoute des morceaux de son PC (seuls l’identifiant et le titre partent, jamais le chemin) ; le serveur choisit le suivant et ordonne à celui qui l’a ajouté de le diffuser. Les morceaux d’un joueur absent sont sautés mais gardés, grisés ; un fichier introuvable ou illisible est retiré et seul son propriétaire reçoit un toast. Pause et reprise à la bonne position ; enceinte éteinte ou cassée, arrêt du serveur : file mise en pause. Écran : navigateur à gauche (« Ajouter »), file à droite (retrait par ×), lecteur en bas (lecture/pause, suivant, vider). (vérifié en jeu, multijoueur)
  - [x] Étape 4a/6 (PR `feat/acoustic-render`, spec [2026-11-17-acoustic-engine-design.md](superpowers/specs/2026-11-17-acoustic-engine-design.md), plan [2026-11-17-acoustic-render.md](superpowers/plans/2026-11-17-acoustic-render.md)) : rendu acoustique dédié. Les flux des enceintes ne passent plus par le moteur sonore vanilla mais par des sources OpenAL propres au mod, sur leur propre thread : loi en 1/d réaliste, portée calculée depuis la fiche technique de l’enceinte (puissance et sensibilité, seuil d’audibilité, plafond) : ≈ 32 blocs × volume pour l’enceinte portable (20 W, 85 dB), avec fondu sur les 20 % finaux, absorption de l’air −0,05 dB/bloc (filtre EFX), coupe des basses −6 dB à 150 Hz, directivité (omni pour la portable, modèle en cône prêt). Au-delà de la limite de sources, seules les enceintes les plus fortes sonnent ; les autres continuent en silence et reviennent au bon endroit du morceau. Le serveur relaie à portée + 8 blocs ; son modèle acoustique se règle dans `config/ravecraft/server.json5` (chaque réglage y est commenté) et est envoyé à chaque joueur. Côté joueur, trois réglages dans Options › Musique et sons : volume RaveCraft, enceintes simultanées (2–32, 8 par défaut), effets acoustiques. (vérifié en jeu)
  - [x] Étape 4b/6 (PR `feat/acoustic-occlusion`, spec [2026-11-17-acoustic-occlusion-design.md](superpowers/specs/2026-11-17-acoustic-occlusion-design.md), plan [2026-11-17-acoustic-occlusion.md](superpowers/plans/2026-11-17-acoustic-occlusion.md)) : étouffement du son à travers les blocs et les milieux. Chaque bloc reçoit une matière acoustique (pierre, bois, verre, métal, terre, neige, laine, feuillage), d'abord par tag `#ravecraft:acoustic/<nom>`, sinon d'après son son de pas, sinon pierre s'il a une collision ; les portes, trappes et vitres fermées bouchent leur axe, les dalles et barrières comptent selon leur volume. Les milieux (air, eau, lave, vide…) viennent des tags de fluide `#ravecraft:medium/<nom>` ou de la dimension ; passer de l'air à l'eau coûte ≈ 20 dB, le vide coupe le son. Le son contourne les murs par les ouvertures proches (détours à un ou deux coudes, chaque ouverture comptée une fois). Le client trace chaque enceinte audible 4 fois par seconde dans un budget de voxels (option « Qualité de l'occlusion » : basse, moyenne, haute) et lisse la perte sur 200 ms. Tout se règle dans la section `"occlusion"` de `config/ravecraft/server.json5` (matières et milieux en listes ouvertes pour les autres mods) ; un ancien fichier est complété et réécrit, l'ancien gardé en `.bak`. (vérifié en jeu)
  - [x] Étape 4c/6 (PR `feat/acoustic-reverb`, spec [2026-11-18-acoustic-reverb-design.md](superpowers/specs/2026-11-18-acoustic-reverb-design.md)) : réverbération selon le lieu (grotte, salle fermée, plein air) mesurée par des rayons autour de l'auditeur, échos dans les grands espaces, et couleur propre au milieu quand la tête est sous l'eau ou dans la lave (réverbération courte et dense). Livré : réverbération EAX de ton lieu et de celui des 2 enceintes les plus fortes hors de ton espace, écho rare sur paroi dure lointaine (17–35 blocs, mesurés perpendiculairement à la paroi pour qu'une falaise plate compte tous ses rayons), préréglages par fluide (chorus actif par défaut sous l'eau), absorption par matière et par milieu, irrégularité du lieu (murs lisses : son plus dur ; grotte : son plus doux), pas de traîne en plein air (RT60 d'Eyring × `(1 − ouverture)³`), entrées de debug F3 `ravecraft:speakers`, `listener`, `reverb`, `streams` et `perf`, section `"reverb"` de la config serveur ; l'option « qualité d'occlusion » règle aussi le nombre de rayons (16/32/48) et le budget par tick (vérifié en jeu).
  - [x] Vue de debug acoustique (PR `feat/acoustic-debug-view`, spec [2026-11-19-acoustic-debug-view-design.md](superpowers/specs/2026-11-19-acoustic-debug-view-design.md)) : dans le monde, F3+U fait défiler aucune → chemins → pièces → tout (message de debug à chaque appui), synchronisé avec les entrées F3+F6 `ravecraft:sound_paths` et `ravecraft:sound_rooms`. Chemins : trajet direct coloré selon la perte cumulée, blocs traversés étiquetés « nom −x dB », détours retenus en pointillés, leurs points de passage en petits cubes cyan (une étiquette par point, avec la perte de chaque détour qui y passe), total au-dessus de chaque enceinte. Pièces : rayons colorés selon l'absorption (ouverts en pointillés gris), rayons de l'écho en jaune, résumé du lieu en haut de l'écran (avec le nombre d'enceintes dans une autre pièce), pièces S1/S2 estompées et visibles à travers les murs. Les traits qui finissent sur le joueur partent de sous ses yeux, sinon on les verrait de face. Aucun coût quand la vue est éteinte (vérifié en jeu).
  - [x] Étape 5/6 : interface complète de l'enceinte, configuration, notifications, en deux PR.
    - [x] 5a (PR `feat/speaker-ui`, spec [2026-11-19-speaker-ui-design.md](superpowers/specs/2026-11-19-speaker-ui-design.md), plan [2026-11-19-speaker-ui.md](superpowers/plans/2026-11-19-speaker-ui.md)) : infobulle de l'objet (valeurs de base, détails avec Maj) ; lecteur complet : barre de progression déplaçable (un seul saut au relâchement, durée lue dans le fichier WAV, FLAC, MP3 ou Ogg), précédent (retour au début après 3 s, historique de 50 morceaux), aléatoire sans répétition dans un tour, qui ne mélange que les morceaux encore à jouer, répétition à trois états (tout, un, aucune), volume 0–100 qui règle la portée, marche/arrêt, commandes désactivées quand l'enceinte est éteinte ; file en playlist avec curseur et séparateur « Tour suivant » ; nouvel écran adaptatif, de 256 × 216 à 640 × 420 selon l'écran, avec sur grand écran la file sur toute la hauteur à droite (fenêtre vanilla, bande de tissu à la couleur de l'enceinte, titre = nom donné à l'enceinte, conservé quand on la casse) ; bibliothèque en arborescence limitée aux dossiers choisis (32 au plus, `config/ravecraft/library.json`), ajoutés par la boîte de sélection moderne de Windows (préparée à l'ouverture de la fenêtre « Dossiers… »), avec un navigateur intégré en arbre dépliable (un + par dossier, grisé pour un dossier déjà couvert), qui ne s'ouvre que si cette boîte ne peut pas s'ouvrir ; vue dossiers ou à plat, avec pour chaque dossier le nombre de morceaux qu'il contient, sous-dossiers compris, une infobulle au survol de chaque ligne (nom complet, puis nombre de morceaux d'un dossier ou, à plat, son dossier) un double-clic sur un morceau ou une playlist qui l'ajoute à la file, et un bouton + qui les met tous en file (ses propres morceaux d'abord, puis chaque sous-dossier par ordre alphabétique, dans la limite de la file) ; index de la bibliothèque enregistré (`config/ravecraft/library-index-local.txt`, 50 000 entrées au plus, dossiers système ignorés), affiché tout de suite à l'ouverture puis remis à jour en arrière-plan (« Mise à jour… »), bouton Rafraîchir qui relit sans rien vider ; barres de défilement déplaçables à la souris ; sous-dossiers exclus depuis la fenêtre « Dossiers… » (arbre, panneau au survol), masqués de la bibliothèque ; onglets Clé USB et Streaming verrouillés (« Bientôt »). (vérifié en jeu)
    - [x] 5b (spec [2026-11-20-speaker-ui-5b-design.md](superpowers/specs/2026-11-20-speaker-ui-5b-design.md), trois PR) : réordonner la file par glisser-déposer (`feat/queue-reorder`, livré : commande `MOVE`, glisser générique dans `RowList`, vérifié en jeu) ; toast « En lecture » de l'enceinte entendue le plus fort et option *Notifications RaveCraft* (`feat/speaker-notifications`, livré : paquet `NowPlayingPayload`, choix de la source suivie dans `core`, toast au style du toast musical vanilla, vérifié en jeu) ; lecture des tags texte, infobulle des morceaux de la bibliothèque (titre et durée, chemin et métadonnées avec Maj), titre partagé « Artiste — Titre », temps visé au survol de la barre de progression (`feat/track-info`, livré : tags MP3, FLAC, Ogg et WAV lus en Java pur dans `core`, cache client par chemin et date de modification, vérifié en jeu). Favoris abandonnés.
    - **Infobulle des enceintes** (prévue pour `v0.1.0`) : survoler une enceinte dans l'inventaire affiche ses valeurs de base pour le joueur, par exemple sa puissance et son profil (liste exacte des valeurs à définir dans la spec de l'étape). Maintenir **Maj** affiche plus d'informations : la fiche technique détaillée (par exemple sensibilité, portée, directivité). Sans Maj, une ligne grisée indique « Maj pour plus d'infos ». Livrée en 5a.
  - [x] Étape 6/6 (spec [2026-11-21-party-speaker-design.md](superpowers/specs/2026-11-21-party-speaker-design.md), deux PR) : 6a enceinte mobile (`feat/carried-speaker`, plan [2026-11-21-carried-speaker.md](superpowers/plans/2026-11-21-carried-speaker.md), livrée, vérifiée en jeu) : l'enceinte est repérée par son identifiant et non plus par la position de son bloc, elle continue de jouer cassée, au sol, en main ou dans l'inventaire (pause quand elle est rangée dans un conteneur), son interface s'ouvre d'un clic droit dans le vide ou avec la touche *Ouvrir l'enceinte* (M par défaut), rappelée dans l'infobulle ; 6b **enceinte de soirée** (`feat/party-speaker`, `ravecraft:party_speaker`, plan [2026-11-21-party-speaker.md](superpowers/plans/2026-11-21-party-speaker.md), livrée, vérifiée en jeu) : 120 W à 87 dB (environ 96 blocs), basses renforcées, son dirigé vers la grille (±60°, −10 dB derrière), grille teintable avec le logo en cuivre, portée sur le dos dans l'emplacement du plastron ou celui de Trinkets Updated s'il est installé. Maj + clic droit dans le vide la met sur le dos ; rendu dans le dos ; l'infobulle est propre à chaque enceinte (puissance, portée, cône de 60°, −10 dB derrière).
- [x] Choisir le deuxième sous-projet : **Matériaux et composants**
- [x] Matériaux et composants (spec [2026-11-22-materials-design.md](superpowers/specs/2026-11-22-materials-design.md), quatre PR), release `v0.2.0`
  - [x] 7a minerais, schiste et matières (PR `feat/materials-ores`, plan [2026-11-22-materials-ores.md](superpowers/plans/2026-11-22-materials-ores.md)) : schiste bitumineux (bitume) et minerai de néodyme des abîmes, avec variantes de texture aléatoires ; famille du schiste (13 blocs : schiste, poli, briques, sculpté, escaliers, dalles, murets) ; génération dans tous les biomes de l'Overworld (schiste Y 0–80, schiste bitumineux Y 20–80 avec un supplément dans les déserts et badlands, néodyme Y −64 à −16) ; néodyme brut, lingot de néodyme, silicium (quartz au haut fourneau), plaquette de silicium (silicium au four) ; blocs de néodyme brut, de néodyme et de silicium (9 ↔ 1) ; tags `c:`, Fortune et Toucher de soie, tailleur de pierre. (vérifié en jeu)
  - [x] 7b socle des machines (PR `feat/machine-core`, plan [2026-11-23-machine-core.md](superpowers/plans/2026-11-23-machine-core.md)) : type de recette machine (ingrédients comptés, sans forme), processus en Java pur, bloc et menu génériques avec livre de recettes propre aux machines, redstone comme carburant ; bobineuse (fil de cuivre, bobine mobile) avec son modèle, sa face animée et son écran (jauge éclair, flèche teintée par l'entrée). (vérifié en jeu)
  - [x] 7c machines (PR `feat/machines`, plan [2026-11-23-machines.md](superpowers/plans/2026-11-23-machines.md)) : magnétiseur (aimants en fer et en néodyme), graveuse (circuit simple, puce) et extrudeuse avec un emplacement de moule (feuille et boîtier en plastique, membrane renforcée, plaque de circuit) ; 4 moules ; le moule change la recette, le changer remet la progression à zéro, les entonnoirs n'y touchent jamais, le livre de recettes échange le moule ou l'affiche en fantôme ; faces animées et particules propres à chaque machine, boucle sonore enregistrée (CC0) tant qu'elle travaille, flèche teintée par le résultat en cours. (vérifié en jeu)
  - [x] 7d composants et recettes finales (PR `feat/components-recipes`, plan [2026-11-23-components-recipes.md](superpowers/plans/2026-11-23-components-recipes.md)) : membrane, haut-parleur simple, carte d'amplification, haut-parleur de grave ; membrane renforcée extrudée à partir de 2 feuilles de plastique ; recettes définitives des deux enceintes (les recettes provisoires vanilla sont supprimées) ; magnétiseur au néodyme et au cuivre, extrudeuse au haut fourneau, moules fabriqués à partir d'un moule vierge ; chaque recette se débloque avec n'importe lequel de ses ingrédients ; infobulle « Pour l'extrudeuse » sur les moules. (vérifié en jeu)
  - [x] Recettes des machines dans Roughly Enough Items (PR `feat/rei-compat`, spec [2026-11-24-rei-compat-design.md](superpowers/specs/2026-11-24-rei-compat-design.md), plan [2026-11-24-rei-compat.md](superpowers/plans/2026-11-24-rei-compat.md)) : mêmes pages que dans JEI, disposition partagée ; machine comme poste de fabrication, flèche de l'écran cliquable, bouton `+` qui remplit une opération. (vérifié en jeu)
- [x] Logo du mod (PR `feat/mod-logo`) : le logo égaliseur en cuivre des enceintes, sur le tissu noir de l'enceinte portable, est l'icône du mod. (vérifié en jeu)
- [x] Choisir le troisième sous-projet : **Gamme d'enceintes et amplification**
- [ ] Gamme d'enceintes et amplification, en trois tranches, dans cet ordre, chacune avec sa spec et son plan ; release `v0.3.0` une fois les trois tranches terminées :
  - [x] 1. Enceintes reliées : plusieurs enceintes jouent le même morceau en même temps ; un caisson de basses et une tête
    - [x] Direction du son calculée (PR `feat/speaker-radiation`, spec [2026-11-25-speaker-radiation-design.md](superpowers/specs/2026-11-25-speaker-radiation-design.md), plan [2026-11-25-speaker-radiation.md](superpowers/plans/2026-11-25-speaker-radiation.md)) : une enceinte se décrit par sa caisse et ses haut-parleurs, le moteur calcule la direction des basses, des médiums et des aigus (vérifié en jeu le 2026-12-08)
    - Les quatre PR suivantes partagent la spec [2026-11-25-linked-speakers-design.md](superpowers/specs/2026-11-25-linked-speakers-design.md).
    - [x] Lecteur, têtes, caissons, grille, pieds, câble simple, son synchronisé (PR `feat/linked-speakers`, plan [2026-11-25-linked-speakers.md](superpowers/plans/2026-11-25-linked-speakers.md)) : lecteur multimédia qui ne sonne pas lui-même et pilote les enceintes reliées ; deux têtes (caoutchouc, moulée) et deux caissons de basses, chacun avec sa fiche technique et sa directivité ; grille amovible et teintable ; pied réglable en hauteur et structure en treillis, un caisson ne se pose que sur le sol ; câble audio teintable, posé et débranché à la main, qui pend entre les deux prises (bouchons en cuivre) et suit la main tant qu'il n'est pas branché ; jusqu'à 8 enceintes et plus en chaîne derrière un lecteur, toutes jouées en même temps sans écho (sources OpenAL démarrées ensemble, une enceinte ajoutée en cours de morceau se cale sur les autres) ; nouveaux composants et recettes, tags `c:`, ordre de l'onglet créatif. (vérifié en jeu le 2026-12-08)
    - [x] Enceintes collées rendues en groupe, puissance qui règle le volume (PR `feat/speaker-groups`, plan [2026-11-29-speaker-groups.md](superpowers/plans/2026-11-29-speaker-groups.md)) : la puissance d'une enceinte règle son volume par rapport à un niveau de référence (`referenceLevelDb`, 98 dB par défaut, réglable dans `config/ravecraft/server.json5`) ; des enceintes du même modèle qui se touchent par une face (au plus 8 par côté) forment un groupe joué par une seule source, plus forte (+10·log10(n) dB) et qui porte plus loin, avec des basses qui s'additionnent et un motif de directivité calculé pour le groupe entier hors du thread de rendu ; le son part de l'enceinte du groupe la plus proche de l'auditeur ; fondu de 200 ms quand un groupe se forme ou se sépare ; le serveur relaie le son à la portée du groupe. (vérifié en jeu le 2026-12-08)
    - [x] Pose réaliste du câble (PR `feat/cable-laying`, plan [2026-11-30-cable-laying.md](superpowers/plans/2026-11-30-cable-laying.md)) : pendant la pose, un clic sur une face solide (mur, sol, plafond) fixe le câble par une attache en cuivre qui consomme un câble, jusqu'à 128 attaches par défaut (réglage serveur `maxCableClips`, de 0 à 512), la longueur maximale comptant entre deux points voisins ; annuler, débrancher ou casser un appareil rend une unité par attache plus une ; si le bloc d'une attache disparaît, le câble se tend quand la nouvelle portée tient, sinon il se coupe en deux bouts libres ; le câble pend en chaînette entre chaque attache. **Bouts libres** ([spec](superpowers/specs/2026-12-01-loose-cable-ends-design.md)) : un câble peut rester dans le monde branché d'un seul côté, pendant à sa dernière attache, sans transporter de son et en occupant sa prise. Accroupi, un clic en l'air met la pose en pause ; s'éloigner trop, changer de dimension, mourir, se déconnecter ou arrêter le serveur laisse aussi un bout libre (une pose dont le départ est dans un chunk non chargé est annulée et remboursée). Câble en main, cliquer un bout libre reprend la pose, cliquer une attache d'un câble complet le coupe (le côté le plus court repart en pose), cliquer une attache d'un câble à bout libre le rembobine, et cliquer le bout libre d'un autre câble de la même couleur le ressoude (`other_color` sinon). Casser un appareil ou un bloc d'attache laisse des bouts libres au lieu de faire tomber le câble. Retours en jeu (§10 de la spec) : changer d'objet en main met la pose en pause (annulée et remboursée sans attache) ; un clic à moins d'un demi-bloc d'un bout libre ou de sa queue le reprend ; pendant la pose, cliquer une de ses attaches la reprend avec les suivantes ; main vide, un clic sur une attache la rend (le câble se tend ou se coupe), accroupi tout le câble revient ; aucun bloc ne peut être posé dans la case d'une attache (`clip_in_the_way`). Toute pose demande au moins 2 câbles en main en survie (`no_spare`) et le total de câbles du monde, de la main, de l'inventaire et du sol ne change jamais. Le bout libre se dessine en demi-bloc droit qui pend de la dernière attache, terminé par une fiche à pointe de cuivre vers le bas (raccourci près du sol). Vérifié en jeu le 2026-12-01 : bout libre au mur et au sol, pause en changeant d'objet, reprise et ressoudure par le bout qui pend, rembobinage, attache enlevée main vide, câble entier repris accroupi, bloc refusé sur une attache, attache de la pose annulée par un nouveau clic.
    - [x] Testeur de réseau (PR `feat/network-tester`, spec [2026-12-01-network-tester-design.md](superpowers/specs/2026-12-01-network-tester-design.md), plan [2026-12-01-network-tester.md](superpowers/plans/2026-12-01-network-tester.md)) : un objet dédié ; un clic droit sur un appareil, une attache ou un bout libre sélectionne son système, visible à travers les blocs tant que le testeur est en main. Une couleur par sortie du lecteur (sortie 1 en bleu, sortie 2 en orange, lecteur en ivoire), appareils en boîtes remplies, attaches en cuivre, bouts libres en rouge ; étiquettes courtes (« 1·2 ») et résumé au-dessus de la barre d'objets ; l'enceinte visée, le lecteur et le chemin entre eux ressortent, le reste pâlit. Forme choisie parmi 4 propositions (A, surbrillance), rendu révisé après essai (A + C), dessin de l'objet A1 « sonde ». (vérifié en jeu le 2026-12-02)
    - [x] Stéréo (PR `feat/stereo`, spec [2026-12-07-stereo-design.md](superpowers/specs/2026-12-07-stereo-design.md), plan [2026-12-07-stereo.md](superpowers/plans/2026-12-07-stereo.md)) : bouton mono/stéréo sur le lecteur multimédia ; prise gauche = canal gauche, prise droite = canal droite, les caissons de basses jouent la somme ; un seul flux Opus stéréo à 96 kbit/s ; étiquettes G/D traduites dans le testeur ; marques à l'arrière, orange pour la prise gauche et bleue pour la droite (face au lecteur, la prise gauche est à gauche), mêmes couleurs dans le testeur ; en mono, les marques disparaissent (état `stereo` du bloc). (vérifié en jeu le 2026-12-08)
  - [ ] 2. Amplis et puissance : amplis séparés, câbles, limite de puissance
    - [ ] a. Enceintes de maison actives (PR `feat/home-speakers`, spec [2026-12-08-home-speakers-design.md](superpowers/specs/2026-12-08-home-speakers-design.md)) : étagère, colonne (bloc double de 1,5 bloc) et caisson de maison, en bois, ampli intégré, reliées au lecteur comme les têtes. En cours : les 36 enceintes (3 modèles en 12 bois) sont faites dans le code (fiches, portées mesurées d'environ 50, 100 et 97 blocs, modèles, textures, recettes avec grille, groupes sans égard au bois, stéréo), tests JUnit et GameTests verts. Reste la vérification en jeu par l'utilisateur : les trois modèles côte à côte en quelques bois, leur son comparé à l'enceinte de soirée, une paire d'étagères en stéréo avec le caisson, un groupe de colonnes, la grille teinte puis retirée.
    - [ ] b. L'ampli : bloc entre le lecteur et les enceintes ; les têtes et caissons pro deviennent passifs
      - [ ] PR `refactor/typed-cable-graph` (spec [2026-12-09-amplifier-design.md](superpowers/specs/2026-12-09-amplifier-design.md), plan [2026-12-09-typed-cable-graph.md](superpowers/plans/2026-12-09-typed-cable-graph.md)) : graphe de câbles à prises typées, sans changement de son. Le signal part de chaque sortie du lecteur et suit les câbles ; une enceinte alimentée par ses deux prises reste muette ; les boucles sont permises, seul un câble d'un appareil vers lui-même est refusé. Depuis la PR `feat/refuse-same-direction` ([spec](superpowers/specs/2026-12-19-socket-plan-design.md)), un câble entre deux sorties (`two_outputs`) ou deux entrées (`two_inputs`) est aussi refusé ; les enceintes se chaînent dans les deux sens. Tests JUnit et GameTests verts ; reste la vérification en jeu.
      - [ ] PR `feat/amplifier` (plan [2026-12-09-amplifier.md](superpowers/plans/2026-12-09-amplifier.md)) : deux amplis (compact et de tournée), chacun avec deux entrées (A, B) et deux sorties, trois modes (stéréo, parallèle, bridge), un gain par canal et un interrupteur, réglés dans leur écran ; les têtes et caissons de soirée deviennent passifs et ne sonnent que derrière un ampli ; les enceintes de maison restent actives et se taisent derrière un ampli ; nouveau composant « filtre passif », qui remplace la carte d’ampli dans la recette des têtes et caissons de soirée. Seules les enceintes qui sonnent s'allument ; les voyants d'entrée de l'ampli suivent le signal ; les barres de niveau du lecteur et des amplis bougent pendant la lecture. Le testeur montre les amplis en violet et les enceintes muettes en rouge, avec la raison (« Pas d'ampli », « Active derrière un ampli », « Alimentée deux fois », « Ampli éteint », « Pas de lecteur »). Tests JUnit et GameTests verts. Reste la vérification en jeu : lecteur → ampli → deux têtes et un caisson en stéréo ; les trois modes ; les gains ; l'ampli éteint ; une tête branchée directement sur le lecteur ; une enceinte de maison sur un ampli ; un monde existant.
        - Note pour la release `v0.3.0` : **les têtes et caissons de soirée ont désormais besoin d'un ampli**. Dans un monde existant, ceux qui sont branchés directement sur le lecteur se taisent jusqu'à l'ajout d'un ampli, et le testeur affiche « Pas d'ampli ».
      - [ ] PR `feat/socket-popup` (spec [2026-12-10-socket-popup-design.md](superpowers/specs/2026-12-10-socket-popup-design.md), plan [2026-12-10-socket-popup.md](superpowers/plans/2026-12-10-socket-popup.md)) : un bouton « Prises » dans l'écran de l'ampli et dans celui d'un lecteur posé ouvre une popup qui montre l'arrière du bloc : chaque prise avec sa LED, l'appareil au bout du câble, le nombre d'enceintes à la suite, le canal (G, D, M) et un triangle orange quand un branchement ne marche pas ; le détail (longueur et direction du câble, alertes) au survol. Le serveur calcule le rapport et le renvoie chaque seconde tant que la popup est ouverte. Tests JUnit et GameTests verts. Reste la vérification en jeu : ampli en parallèle avec un câble sur l'entrée B ; lecteur en stéréo avec une seule sortie branchée.
    - [ ] c. La limite de puissance d'un ampli
      - [ ] PR `feat/amp-power-limit` (spec [2026-12-10-amp-power-limit-design.md](superpowers/specs/2026-12-10-amp-power-limit-design.md), plan [2026-12-10-amp-power-limit.md](superpowers/plans/2026-12-10-amp-power-limit.md)) : chaque canal d'ampli a un budget (400 W compact, 1 000 W tournée, le double sur la sortie A en bridge) ; les enceintes qui sonnent derrière lui le consomment selon leur puissance et le gain. Au-dessus de 100 %, le son de ces enceintes sature (écrêtage doux côté client) et le fond de l'afficheur du canal passe au rouge sombre derrière ses barres (choisi parmi 4 propositions, C) ; au-dessus de 150 % pendant 3 s, le canal se met en protection : ses enceintes se taisent (« Ampli en protection » dans le testeur) et la LED clignote en rouge, jusqu'à ce que l'ampli soit éteint puis rallumé. La protection est sauvegardée avec le bloc. Au survol d'un fader, l'écran de l'ampli montre le gain et la charge du canal (« Charge : 320 / 400 W », vert, orange ou rouge) ; sous le gain d'un canal en protection, un logo attention (nommé au survol). Les barres de niveau suivent la charge du canal (le rouge ne s'allume qu'en vraie saturation, même gain bas). Un caisson passif derrière un ampli en stéréo ne joue que le canal de sa sortie ; seul le caisson actif mélange gauche et droite. La molette de la souris bouge chaque curseur d'un cran : gain de l'ampli, sélecteur de mode, volume, et avancement du morceau (5 s par cran, au survol de la barre). La popup « Prises » montre la charge au survol avec une alerte. Charges recalculées seulement sur événement (câble, enceinte, gain, mode, marche, lecture, réglages acoustiques). Retours en jeu : à l'arrière de l'ampli, chaque prise B est à gauche de sa prise A vue de derrière (A à gauche vue de face, comme la sortie gauche du lecteur), pour que les câbles venant du lecteur ne se croisent pas ; la popup « Prises » aligne les prises sur une ligne dans l'ordre du bloc vu de derrière, étiquettes A au-dessus et B en dessous (choisie parmi 3 maquettes). L'écrêtage pousse le signal bien plus fort (×2,2 à 10 % de surcharge) pour qu'on l'entende dès la zone orange. L'infobulle d'une prise donne le canal transporté (gauche, droite ou mono, selon le mode de l'ampli) et le type d'enceintes à la suite (« 2 caissons de basses à la suite »), plus la longueur ni la direction du câble. Débrancher main vide marche sur les sorties de l'ampli, et ses câbles s'affichent. Tests JUnit et GameTests verts. Reste la vérification en jeu : deux têtes sur un ampli compact (normal), trois (saturation), cinq (protection après 3 s, puis arrêt → marche), un ampli en bridge.
        - Note pour la release `v0.3.0` : dans un monde existant, un système déjà au-dessus de 150 % se met en protection 3 s après le chargement.
    - [ ] d. Table de mixage de sonorisation (spec [2026-12-14-mixing-console-design.md](superpowers/specs/2026-12-14-mixing-console-design.md)) : table analogique et console numérique en modules (2 voies stéréo par bloc) qui fusionnent côte à côte, un seul Master sur le bloc de droite ; voies avec gain, coupe-bas, égaliseur, balance, départs Aux et effets, mute, PFL et fader (porte de bruit, compresseur, égaliseur paramétrique, Matrices, DCA et scènes sur la console numérique) ; mélange en bus chez chaque joueur. PR : `refactor/bus-render`, puis la table analogique en trois PR (`feat/mixer-block`, `feat/mixer-settings`, `feat/mixer-effects`), puis la console numérique en cinq PR après `refactor/table-bus` : `feat/digital-block`, `feat/digital-channel`, `feat/digital-outputs`, `feat/digital-effects`, `feat/digital-scenes`.
      - `feat/mixer-block` : bloc « Table de mixage analogique » (2 voies stéréo par bloc, jusqu'à 8 blocs fusionnés, Master sur le bloc de droite, sortie Aux), câblage, plusieurs lecteurs dans un même système, boucle détectée et signalée. Réglages et effets dans les PR suivantes.
      - `feat/mixer-settings` : réglages de la table : gain, coupe-bas 80 Hz, égaliseur 3 bandes, balance, départs Aux pré ou post-fader, mute et fader par voie, niveau des Aux et du Master. Le son de chaque joueur passe par ces réglages, les vumètres suivent. Écran de la table avec bulles d'aide sur chaque bouton, défilement par colonnes quand la table est large, Master fixé à droite. Réglages gardés dans le bloc et son objet. Effets et pré-écoute (PFL) dans la PR suivante. Corrections : réglages plafonnés à 8 voies et 8 Aux (un objet forgé ne déconnecte plus), vumètres sûrs entre fils, coupe-bas et gain sans clic, chemins gardés ou fondus quand un câble change, départs Aux qui suivent leur bloc quand la table s'agrandit ou se coupe.
      - `feat/mixer-effects` : réverbération de la table (salle, hall ou plaque, une par table sur le bloc Master) : départ Rev par voie après le fader, retour réglable dans le Master. Pré-écoute (PFL) : le bouton P d'une voie la fait entendre au casque du joueur qui a l'écran ouvert, avant le fader, en phase avec la salle ; les autres joueurs n'entendent rien de différent ; fermer l'écran ou se déconnecter coupe le PFL.
      - `refactor/table-bus` : les morceaux de plusieurs lecteurs branchés sur une même table sont additionnés avant d'arriver aux enceintes : une seule source sonore par groupe d'enceintes, et des vumètres qui montrent la vraie somme. Base des limiteurs et compresseurs de la console numérique.
      - `feat/digital-block` : bloc de la console numérique (2 voies, 1 Aux et 1 Matrice par bloc, Master sur le bloc de droite), fusion, recette, popup « Prises », et un écran qui montre les vrais niveaux et égaliseurs. Ses Matrices restent muettes jusqu'à `feat/digital-outputs`.
      - `feat/digital-channel` (plan [2026-12-16-digital-channel.md](superpowers/plans/2026-12-16-digital-channel.md)) : les traitements d'une voie numérique (coupe-bas réglable, porte de bruit, compresseur, égaliseur à 4 bandes) et la fenêtre de la console : une page par traitement avec sa courbe, les tranches en bas, le Master toujours visible.
      - `feat/digital-outputs` (plan [2026-12-16-digital-outputs.md](superpowers/plans/2026-12-16-digital-outputs.md)) : égaliseur et limiteur du Master et des Aux, Matrices qui mélangent le Master et les Aux, avec leurs pages et leurs tranches dans la fenêtre.
      - `feat/digital-effects` (plan [2026-12-16-digital-effects.md](superpowers/plans/2026-12-16-digital-effects.md)) : 2 effets par bloc, réverbération ou délai au tempo tapé, avec un départ par voie et un retour dans le Master et dans chaque Aux ; pages « Effets », « Envois » et « Retours ». Un bloc ajouté à la table ne coupe plus le son.
      - `feat/digital-scenes` (plan [2026-12-16-digital-scenes.md](superpowers/plans/2026-12-16-digital-scenes.md)) : 4 DCA, un fader qui commande plusieurs voies, et 8 scènes qui gardent tous les réglages de la table, avec leurs pages « DCA » et « Scènes ». Les scènes restent dans le bloc Master et son objet, et suivent le rôle Master.
      - [ ] PR `refactor/bus-render` (plan [2026-12-14-bus-render.md](superpowers/plans/2026-12-14-bus-render.md)) : le rendu passe par un bus stéréo en flottants (`MixBus`) au lieu du PCM brut d'un flux ; aucun changement audible.
  - [ ] 3. Grands systèmes : murs d'enceintes, blocs de festival
    - Idée pour plus tard : un processeur de diffusion, bloc entre le lecteur et les amplis, avec un filtrage réglable par sortie (coupure des caissons et des têtes, aujourd'hui figée par modèle dans `lowCutHz` / `highCutHz`). Pas de délai : le son direct arrive sans temps de trajet dans le moteur, donc des enceintes lointaines ne créent pas d'écho à recaler.
    - Idées pour plus tard, à évaluer selon leur utilité avec notre moteur de son : table de mixage de sonorisation (équilibrer plusieurs sources jouées en même temps, par exemple plusieurs lecteurs ou consoles DJ qui se relaient ; à ne pas confondre avec la console DJ, avec crossfader et pré-écoute, qui appartient au sous-projet DJ), égaliseur et compresseur, répartiteur / distributeur de ligne (une entrée vers plusieurs amplis). Bien plus tard : réseau audio (plusieurs canaux sur un seul câble).
- [x] Règles de code Java appliquées à tout le mod (PR `chore/java-dev-rules`, spec [2026-12-02-java-dev-rules-design.md](superpowers/specs/2026-12-02-java-dev-rules-design.md)) : Checkstyle, PMD et ArchUnit vérifiés par `./gradlew codeQuality` (job CI séparé) ; plus d'état `static` mutable, l'état du serveur vit dans un objet créé au démarrage ; `world`, `block`, `blockentity` et `item` signalent leurs changements à `network` par une interface ; classes de jeu (audio, blocs, câbles), écrans et rendu découpés par responsabilité, leur logique sortie dans `core` avec ses tests (plans [server-state](superpowers/plans/2026-12-02-server-state.md), [world-network-inversion](superpowers/plans/2026-12-02-world-network-inversion.md), [game-classes-audio](superpowers/plans/2026-12-02-game-classes-audio.md), [game-classes-blocks](superpowers/plans/2026-12-02-game-classes-blocks.md), [game-classes-cables](superpowers/plans/2026-12-02-game-classes-cables.md), [screens-render-split](superpowers/plans/2026-12-06-screens-render-split.md)). Corrections de l'audit : table des pistes sauvegardée de façon atomique hors du thread client, budgets réseau d'un joueur qui part oubliés à un seul endroit, mémoire de réverbération vidée au silence. Aucun changement de jeu attendu. (vérifié en jeu le 2026-12-08)
- [ ] Architecture de `core.cable` (spec [2026-12-17-cable-architecture-design.md](superpowers/specs/2026-12-17-cable-architecture-design.md)) : un seul endroit décide du trajet du signal (PR `refactor/signal-path`), puis rangement du package en six (PR `refactor/cable-packages`). Aucun changement en jeu.

### Prévu plus tard (décidé pendant le socle audio)
- Contrôle des appareils par **propriétaire + invités + verrou** (pour l'instant, contrôle ouvert à tous).
- **Pochette** des fichiers dans la bibliothèque (les tags texte et les durées sont livrés en 5b, dans l'infobulle des morceaux).
- **EMI** : mêmes pages de recettes que JEI et REI, quand EMI sortira pour Minecraft 26.x (dernière version connue : 1.21.1).
