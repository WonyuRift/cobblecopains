# Cobblecopains

Mod Minecraft **1.21.1** pour **NeoForge**, basé sur **Cobblemon** et **Create**.

## Démarrer

Il faut un JDK 21 (Gradle le télécharge s'il n'est pas trouvé). Ouvrir le dossier dans IntelliJ IDEA, ou utiliser le terminal :

| Commande | Effet |
|---|---|
| `gradlew runClient` | Lance le jeu avec le mod, Cobblemon et Create |
| `gradlew runServer` | Lance un serveur de test (accepter l'EULA dans `run/eula.txt`) |
| `gradlew runData` | Génère recettes, modèles, loot tables... dans `src/generated/resources` |
| `gradlew build` | Crée le fichier `.jar` du mod dans `build/libs` |

Le premier lancement est long : il télécharge Minecraft, NeoForge et Cobblemon (environ 150 Mo).

## Où mettre quoi

| Emplacement | Contenu |
|---|---|
| `gradle.properties` | Toutes les versions et les infos du mod |
| `src/main/java/fr/cobblecopains/registry` | Déclaration des blocs et des objets |
| `src/main/java/fr/cobblecopains/integration` | Code qui utilise l'API de Cobblemon |
| `src/main/resources/assets/cobblecopains` | Traductions, textures, modèles |
| `src/main/resources/data/cobblecopains` | Recettes, loot tables, données Cobblemon (à créer au besoin) |
| `src/main/templates` | Fiche du mod, remplie depuis `gradle.properties` |

## PNJ et quêtes

### En jeu, avec l'atelier

`/atelier` (ou `/workshop`) ouvre un menu pour créer, modifier, placer et supprimer des PNJ et des quêtes. Il faut être opérateur, ou avoir activé les commandes dans son monde solo. Tout marche aussitôt, sans `/reload`.

- **Apparence** : un joueur, une créature de Minecraft ou d'un autre mod, ou un Pokémon avec ses formes et sa version chromatique. La taille va de 10 à 500 %.
- **Skin** d'un joueur : un fichier PNG de 64x64, choisi ou glissé dans la fenêtre du jeu, ou le pseudo d'un joueur.
- **Équipement** : une armure, un objet dans chaque main, et n'importe quel objet sur la tête. « Copier ce que je porte » garde les enchantements, les couleurs et les motifs. Le PNJ ne perd jamais ses objets. Une créature montre ce que Minecraft lui permet de porter, et un Pokémon seulement l'objet en main.
- **Textes** : le bouton de langue passe du français à l'anglais. S'il manque une langue, l'autre s'affiche.
- **Raccourci** : en créatif, accroupi + clic droit sur un PNJ ouvre son formulaire.

Une quête avance par étapes. Pour chacune, on choisit :

- **Les objectifs** : parler à un PNJ, apporter ou fabriquer un objet, capturer, faire évoluer, montrer ou vaincre des Pokémon, gagner un combat, miner, récolter, pêcher, trouver un endroit, un biome ou une dimension.
- **La fin** : aller voir un PNJ, ou passer à la suite tout seul.
- **Les réponses** : jusqu'à 3 par étape. Chacune peut donner une récompense et mener à une autre étape.

La quête entière a ses récompenses (objets, Pokémon, expérience, commande) et ses règles : la refaire chaque jour ou chaque semaine, la finir en un temps limité, la faire en groupe.

Ces PNJ et ces quêtes sont enregistrés dans le monde, dans `cobblecopains/npcs` et `cobblecopains/quests`. Pour les utiliser dans un autre monde, il suffit de copier ces dossiers. Ce qu'on supprime est gardé dans un sous-dossier `deleted`.

### Pour les joueurs

La touche **J** ouvre le journal : quêtes en cours, quêtes terminées et groupe. La quête suivie s'affiche à droite de l'écran.

Dans une quête de groupe, tout le monde avance ensemble et reçoit la récompense. Un groupe a 6 joueurs au plus.

En combat, le bouton **Caméra**, au-dessus des messages, change de vue. Le jeu retient le choix.

- **Normale** : les yeux du joueur.
- **Combat** : derrière son Pokémon, face à l'adversaire.
- **Cinéma** : pareil, avec un gros plan sur l'attaquant puis une vue de profil à chaque attaque.

Clic droit et glisser pour tourner, molette pour zoomer.

### Dans le mod, avec des fichiers

Pour le contenu livré avec le mod. Le nom du fichier sert d'identifiant, et l'atelier montre ces PNJ et ces quêtes sans pouvoir les modifier.

| Quoi | Où |
|---|---|
| Un PNJ | `src/main/resources/data/cobblecopains/npcs` |
| Une quête | `src/main/resources/data/cobblecopains/quests` |
| Les textes, en français et en anglais | `src/main/resources/assets/cobblecopains/lang` |

Une quête simple, donnée par le Guide :

```json
{
  "npc": "cobblecopains:guide",
  "requires": ["cobblecopains:first_captures"],
  "objectives": [
    { "type": "talk", "npc": "cobblecopains:trainer" },
    { "type": "capture", "species": "cobblemon:pikachu", "count": 2 },
    { "type": "battle", "count": 1 },
    { "type": "item", "item": "minecraft:apple", "count": 3 }
  ],
  "rewards": [{ "id": "cobblemon:poke_ball", "count": 5 }]
}
```

`requires`, `species`, `count` et `rewards` sont facultatifs. Pour une quête `exemple.json`, les textes sont `quest.cobblecopains.exemple.title`, `.offer`, `.progress`, `.done`, et `.talk.<pnj>` pour chaque PNJ à qui parler.

La même idée avec des étapes, un choix et des règles :

```json
{
  "npc": "cobblecopains:guide",
  "repeat": "daily",
  "time_limit": 30,
  "group": 1,
  "steps": [
    {
      "objectives": [
        { "type": "mine", "block": "minecraft:iron_ore", "count": 12 },
        { "type": "place", "pos": [120, 40, -60], "radius": 8 }
      ],
      "auto": true
    },
    {
      "npc": "cobblecopains:trainer",
      "choices": [
        { "rewards": [{ "id": "minecraft:torch", "count": 16 }] },
        { "next": "end" }
      ]
    },
    { "objectives": [{ "type": "defeat", "pokemon_type": "rock", "count": 3 }] }
  ],
  "rewards": [
    { "id": "cobblemon:great_ball", "count": 4 },
    { "type": "pokemon", "species": "cobblemon:geodude", "level": 12 },
    { "type": "experience", "count": 150 },
    { "type": "command", "command": "title @s actionbar \"Bravo !\"" }
  ]
}
```

| Objectif | Champs |
|---|---|
| `talk` | `npc` |
| `item`, `craft` | `item`, `count` |
| `capture`, `evolve`, `defeat` | `species` ou `pokemon_type`, `shiny`, `count` |
| `show` | `species` ou `pokemon_type`, `shiny`, `level` |
| `battle` | `npc`, `count` |
| `mine` | `block`, `count` |
| `harvest` | `crop`, `count` |
| `fish` | `count` |
| `place` | `pos`, `radius`, `dimension`, `name` |
| `biome`, `dimension` | du même nom |

- `auto` : la suite vient sans aller voir de PNJ. Sinon c'est `npc`, ou celui qui donne la quête.
- `next` : le numéro d'une étape plus loin, ou `"end"`. Sans lui, c'est l'étape suivante.
- `repeat` : `always`, `daily` ou `weekly`. `time_limit` est en minutes.
- `group` : le nombre de joueurs qu'il faut pour commencer. `1` permet le groupe sans l'imposer.
- Textes : `.choice1` et `.choice1.reply` pour la première réponse. À partir de la deuxième étape, on ajoute son numéro : `quest.cobblecopains.exemple.step2.done`.

### Commandes

| Commande | Effet |
|---|---|
| `/atelier` ou `/workshop` | Ouvre l'atelier (opérateurs) |
| `/spawnnpc cobblecopains:guide` | Place un PNJ du mod (opérateurs) |
| `/quetes` ou `/quests` | Montre ses quêtes en cours |
| `/quetes track <quête>`, `untrack` | Affiche une quête à droite de l'écran, ou aucune |
| `/quetes abandon <quête>` | Abandonne une quête |
| `/groupe` ou `/group` | Montre son groupe. Suivi de `invite`, `accept`, `decline`, `leave` ou `kick`, il le change |
| `/quetes start <quête>` | Commence ou recommence une quête (opérateurs) |
| `/quetes reset <quête>` | Oublie une quête (opérateurs) |

Une erreur dans un fichier est signalée dans la console, au démarrage ou après `/reload`.

## Attaques animées

Les 257 attaques que les starters de Kanto, de Johto, de Hoenn, de Sinnoh, d'Unys, de Kalos, d'Alola, de Galar et de Paldea et leurs évolutions apprennent en montant de niveau ont nos propres effets, ainsi que les 132 attaques des familles de Pikachu, d'Ectoplasma, de Lucario, de Dracolosse, de Léviator, de Mewtwo, de Mew, de Ronflex, de Rondoudou, de Miaouss, de Carchacrok et d'Évoli, des oiseaux légendaires, de Rayquaza, de Kyogre et de Groudon, soit 389 en tout. Elles marchent avec tous les Pokémon.

Pour en ajouter une :

Les attaques signature et les très puissantes (100 de puissance ou plus) ont droit au grand spectacle, comme Fatal-Foudre : le monde change de teinte (`dim`), un flash (`flash`), une onde de choc (`shockwave`), des fissures qui brillent (`cracks`, `glowCracks`) et des pierres qui volent (`debris`), toutes dans `Attack`.

1. Regarder si une famille existante convient, dans `client/attack`. Il suffit alors d'ajouter un `Style` : `TackleAttack` (charges), `RollAttack` (roulades), `FuryAttack` (coups répétés), `SlashAttack` (griffes), `BiteAttack` (crocs), `OrbAttack` (boules, lune, bouquet et bulle), `SeedAttack` (graines), `BladeAttack` (feuilles, étoiles et lames), `StreamAttack` (jets et rayons), `WaveAttack` (vagues), `PowderAttack` (poudres), `GuardAttack` (défenses), `ScreenAttack` (murs), `BoostAttack` (soins et renforts), `TauntAttack` (intimidations, cris et chants), `PunchAttack` (poings, pieds, becs, branche et os), `DrainAttack` (vols de vie), `MudAttack` (sable et boue), `RockAttack` (rochers, objets lancés, picots et pouvoir antique), `SurfAttack` (déferlantes), `SightAttack` (regards), `VortexAttack` (tourbillons de feu, d'eau, de feuilles ou de vent), `MindAttack` (méditer, comploter, danser avec des épées, s'enrouler, tenir bon, tambouriner, hurler, métronome), `MistAttack` (brume, arrosage, brume noire, champ brumeux et champ herbu), `TeaseAttack` (provoquer, charmer, séduire, se vanter, applaudir, en vouloir, envoyer un baiser, faire ami-ami), `BindAttack` (ligoter et serrer), `PsyAttack` (pouvoirs psychiques), `SunnyDayAttack` (soleil), `LickAttack` (léchouille), `SubstituteAttack` (clonage), `MatBlockAttack` (tatami), `DrumAttack` (tambour), `CourtChangeAttack` (changer de côté), `HexAttack` (cercle maudit), `BoltAttack` (éclairs), `ThunderAttack` (orage et foudre géante), `PsystrikeAttack` (Frappe Psy), `HyperBeamAttack` (Ultralaser), `GigaImpactAttack` (Giga Impact), `MegahornAttack` (Mégacorne), `BraveBirdAttack` (Rapace), `DigAttack` (tunnel), `StormAttack` (tempête de sable et chute de neige), `MetalBurstAttack` (coup de métal rendu), `FreezeAttack` (bloc de glace), `GroundAttack` (le sol qui explose, se dresse ou s'ouvre), `TailwindAttack` (vent arrière), `MementoAttack` (souvenir), `SpellAttack` (sorts des spectres : hypnose, onde folie, regard noir, cauchemar, lien du destin, requiem), `CareAttack` (soigner et aider : vibra soin, fontaine de vie, coup d'main, atterrissage, soin, relais, recyclage), `BellyAttack` (ce qu'il garde dans son ventre : stockage, avale, relâche, éructation), `SleepAttack` (dormir : repos, blabla dodo, ronflement), `BlockAttack` (barrage). `Zap` dessine les éclairs en zigzag pour toutes les familles.
2. Sinon, créer sa classe. Les formes de base sont dans `Brush`, les morceaux qui volent dans `Bit`, les matières (feu, eau, plante…) dans `Look`. `RushAttack` fait bondir l'attaquant, `VolleyAttack` lance des projectiles, `Nudge` déplace, tourne, fait rouler, étire ou écrase le modèle d'un Pokémon. `Brush.copy` redessine un Pokémon ailleurs (pour ses doubles), `Brush.block` un bloc du terrain (pour Séisme) et `Brush.state` un bloc qui n'est pas dans le monde (le marteau de Martobois). `Limb` dessine les membres et ce qu'on tient : poing, main, pied, bec, marteau, épée.
3. Lui donner un nom dans `ClientAttacks`.
4. Créer `data/cobblemon/action_effects/moves/<attaque>.json`, avec le nom que Cobblemon donne à l'attaque. C'est lui qui règle les sons et les pauses. Si Cobblemon a aussi un fichier pour une seule espèce, comme `watershuriken_greninja.json`, il passe avant : le remplacer par une copie du nôtre.

```json
{ "type": "cobblecopains:attack", "attack": "ember", "charge": 1.25, "travel": 0.4 }
```

`charge` est le temps d'élan et `travel` le temps de trajet, en secondes. `alone`, facultatif, est ce qu'on montre au premier tour d'une attaque qui en prend deux, comme Lance-Soleil. Les images sont dans `textures/attack`.

## Installer le mod

Les joueurs et le serveur ont besoin de NeoForge, [Cobblemon](https://modrinth.com/mod/cobblemon), [Create](https://modrinth.com/mod/create) et [Kotlin for Forge](https://modrinth.com/mod/kotlin-for-forge), aux versions indiquées dans `gradle.properties`.
