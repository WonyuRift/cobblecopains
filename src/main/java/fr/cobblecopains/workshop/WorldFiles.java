package fr.cobblecopains.workshop;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import fr.cobblecopains.Cobblecopains;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Predicate;
import java.util.stream.Stream;

/**
 * Ce qui est créé en jeu, dans {@code <monde>/cobblecopains/<dossier>} : un fichier JSON par élément, au même format que
 * les fichiers du mod. Un élément supprimé va dans le sous-dossier {@code deleted}, pour pouvoir le récupérer.
 */
public final class WorldFiles<T> {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final String DELETED = "deleted";

    private final String folder;
    private final Codec<T> codec;

    public WorldFiles(String folder, Codec<T> codec) {
        this.folder = folder;
        this.codec = codec;
    }

    public Path file(MinecraftServer server, ResourceLocation id, String extension) {
        return folder(server).resolve(id.getPath() + extension);
    }

    public Map<ResourceLocation, T> load(MinecraftServer server) {
        Map<ResourceLocation, T> loaded = new TreeMap<>();
        for (Path file : list(folder(server))) {
            String name = file.getFileName().toString();
            ResourceLocation id = ResourceLocation.tryBuild(Cobblecopains.MOD_ID, name.substring(0, name.length() - ".json".length()));
            if (id == null) {
                Cobblecopains.LOGGER.error("{} ignoré : le nom doit être en minuscules, sans espace ni accent", file);
                continue;
            }
            try {
                JsonElement json = JsonParser.parseString(Files.readString(file));
                codec.parse(ops(server.registryAccess()), json)
                        .ifSuccess(value -> loaded.put(id, value))
                        .ifError(error -> Cobblecopains.LOGGER.error("{} ignoré : {}", file, error.message()));
            } catch (IOException | JsonParseException exception) {
                Cobblecopains.LOGGER.error("{} ignoré : {}", file, exception.getMessage());
            }
        }
        return loaded;
    }

    public void save(MinecraftServer server, ResourceLocation id, T value) throws IOException {
        JsonElement json = codec.encodeStart(ops(server.registryAccess()), value).getOrThrow(IOException::new);
        write(file(server, id, ".json"), GSON.toJson(json).getBytes(StandardCharsets.UTF_8));
    }

    /** Écrit à côté puis remplace, pour ne jamais laisser un fichier à moitié écrit. */
    public static void write(Path file, byte[] content) throws IOException {
        Files.createDirectories(file.getParent());
        Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
        Files.write(temporary, content);
        Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
    }

    public void delete(MinecraftServer server, ResourceLocation id, String... extensions) throws IOException {
        Path deleted = folder(server).resolve(DELETED);
        Files.createDirectories(deleted);
        for (String extension : extensions) {
            Path file = file(server, id, extension);
            if (Files.exists(file)) {
                Files.move(file, deleted.resolve(file.getFileName()), StandardCopyOption.REPLACE_EXISTING);
            }
        }
    }

    public boolean isDeleted(MinecraftServer server, ResourceLocation id) {
        return Files.exists(folder(server).resolve(DELETED).resolve(id.getPath() + ".json"));
    }

    /** Un identifiant libre à partir d'un nom : « Maître Élie » devient {@code cobblecopains:maitre_elie}. */
    public ResourceLocation newId(MinecraftServer server, String name, String fallback, Predicate<ResourceLocation> taken) {
        String path = Normalizer.normalize(name, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_").replaceAll("^_|_$", "");
        if (path.isEmpty()) {
            path = fallback;
        }
        ResourceLocation id = Cobblecopains.id(path);
        // L'identifiant d'un élément supprimé n'est pas repris : des PNJ ou des joueurs peuvent encore s'en servir
        for (int i = 2; taken.test(id) || isDeleted(server, id); i++) {
            id = Cobblecopains.id(path + "_" + i);
        }
        return id;
    }

    private Path folder(MinecraftServer server) {
        return server.getWorldPath(LevelResource.ROOT).resolve(Cobblecopains.MOD_ID).resolve(folder);
    }

    private static DynamicOps<JsonElement> ops(HolderLookup.Provider registries) {
        return registries.createSerializationContext(JsonOps.INSTANCE);
    }

    private static List<Path> list(Path folder) {
        if (!Files.isDirectory(folder)) {
            return List.of();
        }
        try (Stream<Path> files = Files.list(folder)) {
            return files.filter(file -> file.getFileName().toString().endsWith(".json")).sorted().toList();
        } catch (IOException exception) {
            Cobblecopains.LOGGER.error("Dossier illisible : {}", folder, exception);
            return List.of();
        }
    }
}
