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

## Installer le mod

Les joueurs et le serveur ont besoin de NeoForge, [Cobblemon](https://modrinth.com/mod/cobblemon), [Create](https://modrinth.com/mod/create) et [Kotlin for Forge](https://modrinth.com/mod/kotlin-for-forge), aux versions indiquées dans `gradle.properties`.
