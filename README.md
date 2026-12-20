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

Tout se fait avec des fichiers, sans coder. Le nom du fichier sert d'identifiant.

| Quoi | Où |
|---|---|
| Un PNJ | `src/main/resources/data/cobblecopains/npcs` |
| Une quête | `src/main/resources/data/cobblecopains/quests` |
| Les textes, en français et en anglais | `src/main/resources/assets/cobblecopains/lang` |

Une quête donnée par le Guide, avec les quatre types d'objectifs :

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

`requires`, `species`, `count` et `rewards` sont facultatifs. Pour une quête `exemple.json`, il faut les textes `quest.cobblecopains.exemple.title`, `.offer`, `.progress`, `.done`, et `.talk.<pnj>` pour chaque PNJ à qui parler.

| Commande | Effet |
|---|---|
| `/spawnnpc cobblecopains:guide` | Place un PNJ (opérateurs) |
| `/quetes` ou `/quests` | Montre ses quêtes en cours |
| `/quetes start <quête>` | Commence ou recommence une quête (opérateurs) |
| `/quetes reset <quête>` | Oublie une quête (opérateurs) |

Une erreur dans un fichier est signalée dans la console, au démarrage ou après `/reload`.

## Installer le mod

Les joueurs et le serveur ont besoin de NeoForge, [Cobblemon](https://modrinth.com/mod/cobblemon), [Create](https://modrinth.com/mod/create) et [Kotlin for Forge](https://modrinth.com/mod/kotlin-for-forge), aux versions indiquées dans `gradle.properties`.
