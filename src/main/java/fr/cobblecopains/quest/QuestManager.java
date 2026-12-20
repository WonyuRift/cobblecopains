package fr.cobblecopains.quest;

import com.cobblemon.mod.common.api.pokemon.PokemonSpecies;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import fr.cobblecopains.Cobblecopains;
import fr.cobblecopains.npc.NpcNames;
import fr.cobblecopains.workshop.WorldFiles;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.neoforge.common.conditions.ConditionalOps;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;

/**
 * Toutes les quêtes : celles des fichiers du mod, chargées au démarrage et à chaque {@code /reload}, et celles écrites en jeu,
 * enregistrées dans le monde. Pour un même identifiant, celle du monde gagne.
 */
public final class QuestManager extends SimpleJsonResourceReloadListener {
    private static final WorldFiles<Quest> FILES = new WorldFiles<>("quests", Quest.CODEC);

    private static Map<ResourceLocation, Quest> fromMod = Map.of();
    private static final Map<ResourceLocation, Quest> FROM_WORLD = new TreeMap<>();
    private static Map<ResourceLocation, Quest> quests = Map.of();

    public QuestManager() {
        super(new Gson(), "quests");
    }

    public static Map<ResourceLocation, Quest> all() {
        return quests;
    }

    @Nullable
    public static Quest get(ResourceLocation id) {
        return quests.get(id);
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        ConditionalOps<JsonElement> ops = makeConditionalOps();
        Map<ResourceLocation, Quest> loaded = new TreeMap<>();
        files.forEach((id, json) -> {
            // D'autres mods peuvent avoir leur propre dossier « quests »
            if (id.getNamespace().equals(Cobblecopains.MOD_ID)) {
                // Une quête lisible en partie est ignorée aussi : il lui manquerait un objectif ou une récompense
                Quest.CODEC.parse(ops, json)
                        .ifSuccess(quest -> loaded.put(id, quest))
                        .ifError(error -> Cobblecopains.LOGGER.error("Quête {} ignorée : {}", id, error.message()));
            }
        });
        fromMod = loaded;
        merge();
        Cobblecopains.LOGGER.info("{} quêtes chargées", fromMod.size());
    }

    private static void merge() {
        Map<ResourceLocation, Quest> merged = new TreeMap<>(fromMod);
        merged.putAll(FROM_WORLD);
        quests = Collections.unmodifiableMap(merged);
    }

    public static void loadWorld(MinecraftServer server) {
        FROM_WORLD.clear();
        FROM_WORLD.putAll(FILES.load(server));
        merge();
        Cobblecopains.LOGGER.info("{} quêtes écrites en jeu", FROM_WORLD.size());
    }

    public static void clearWorld() {
        FROM_WORLD.clear();
        merge();
    }

    public static boolean isFromWorld(ResourceLocation id) {
        return FROM_WORLD.containsKey(id);
    }

    public static ResourceLocation newId(MinecraftServer server, String title) {
        return FILES.newId(server, title, "quete", quests::containsKey);
    }

    public static void save(MinecraftServer server, ResourceLocation id, Quest quest) throws IOException {
        FILES.save(server, id, quest);
        FROM_WORLD.put(id, quest);
        merge();
    }

    public static void delete(MinecraftServer server, ResourceLocation id) throws IOException {
        FILES.delete(server, id, ".json");
        FROM_WORLD.remove(id);
        merge();
    }

    /** Signale les noms mal écrits. À appeler quand les données de Cobblemon sont chargées. */
    public static int logProblems() {
        int problems = 0;
        for (Map.Entry<ResourceLocation, Quest> entry : quests.entrySet()) {
            Quest quest = entry.getValue();
            problems += check(entry.getKey(), "PNJ", quest.npc(), NpcNames.exists(quest.npc()));
            for (ResourceLocation required : quest.requires()) {
                problems += check(entry.getKey(), "quête", required, quests.containsKey(required));
            }
            for (QuestObjective objective : quest.objectives()) {
                if (objective instanceof QuestObjective.Talk talk) {
                    problems += check(entry.getKey(), "PNJ", talk.npc(), NpcNames.exists(talk.npc()));
                } else if (objective instanceof QuestObjective.Capture capture && capture.species().isPresent()) {
                    ResourceLocation species = capture.species().get();
                    problems += check(entry.getKey(), "espèce", species, PokemonSpecies.getByIdentifier(species) != null);
                }
            }
        }
        return problems;
    }

    private static int check(ResourceLocation quest, String kind, ResourceLocation id, boolean exists) {
        if (!exists) {
            Cobblecopains.LOGGER.warn("Quête {} : {} inconnu(e) : {}", quest, kind, id);
        }
        return exists ? 0 : 1;
    }
}
