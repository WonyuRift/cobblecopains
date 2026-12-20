package fr.cobblecopains.quest;

import com.cobblemon.mod.common.api.npc.NPCClasses;
import com.cobblemon.mod.common.api.pokemon.PokemonSpecies;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import fr.cobblecopains.Cobblecopains;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.neoforge.common.conditions.ConditionalOps;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;

/** Charge les quêtes au démarrage du serveur et à chaque {@code /reload}. */
public final class QuestManager extends SimpleJsonResourceReloadListener {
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
        quests = Collections.unmodifiableMap(loaded);
        Cobblecopains.LOGGER.info("{} quêtes chargées", quests.size());
    }

    /** Signale les noms mal écrits. À appeler quand les données de Cobblemon sont chargées. */
    public static int logProblems() {
        int problems = 0;
        for (Map.Entry<ResourceLocation, Quest> entry : quests.entrySet()) {
            Quest quest = entry.getValue();
            problems += check(entry.getKey(), "PNJ", quest.npc(), NPCClasses.getByIdentifier(quest.npc()) != null);
            for (ResourceLocation required : quest.requires()) {
                problems += check(entry.getKey(), "quête", required, quests.containsKey(required));
            }
            for (QuestObjective objective : quest.objectives()) {
                if (objective instanceof QuestObjective.Talk talk) {
                    problems += check(entry.getKey(), "PNJ", talk.npc(), NPCClasses.getByIdentifier(talk.npc()) != null);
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
