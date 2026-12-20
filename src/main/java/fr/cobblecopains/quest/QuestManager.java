package fr.cobblecopains.quest;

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
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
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
    public static int logProblems(MinecraftServer server) {
        int problems = 0;
        for (Map.Entry<ResourceLocation, Quest> entry : quests.entrySet()) {
            for (QuestProblem problem : unknownNames(server, entry.getValue())) {
                Cobblecopains.LOGGER.warn("Quête {} : {}", entry.getKey(), problem.message().getString());
                problems++;
            }
        }
        return problems;
    }

    /** Ce que la quête utilise et qui n'existe pas. */
    public static List<QuestProblem> unknownNames(MinecraftServer server, Quest quest) {
        List<QuestProblem> problems = new ArrayList<>();
        quest.npcs().distinct().filter(npc -> !NpcNames.exists(npc)).forEach(npc -> problems.add(new QuestProblem("unknown_npc", npc.toString())));
        quest.requires().stream().filter(required -> !quests.containsKey(required))
                .forEach(required -> problems.add(new QuestProblem("unknown_quest", required.toString())));
        quest.rewards().forEach(reward -> reward.problem().ifPresent(problems::add));
        for (Quest.Step step : quest.steps()) {
            step.objectives().forEach(objective -> objective.problem(server).ifPresent(problems::add));
            step.choices().forEach(choice -> choice.rewards().forEach(reward -> reward.problem().ifPresent(problems::add)));
        }
        return problems;
    }
}
