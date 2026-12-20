package fr.cobblecopains.quest;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.ResourceLocation;

import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** L'avancement d'un joueur, enregistré avec lui. Les règles sont dans {@link QuestService}. */
public final class QuestLog {
    public static final Codec<QuestLog> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.unboundedMap(ResourceLocation.CODEC, Codec.unboundedMap(Codec.STRING, Codec.INT))
                    .lenientOptionalFieldOf("active", Map.of()).forGetter(log -> log.active),
            ResourceLocation.CODEC.listOf().optionalFieldOf("completed", List.of()).forGetter(log -> List.copyOf(log.completed))
    ).apply(instance, QuestLog::new));

    /**
     * Pour chaque quête en cours, l'avancement de chaque objectif, sous le nom {@link QuestObjective#key()}.
     * Une quête peut donc être modifiée pendant qu'un joueur la fait : les objectifs gardés ne bougent pas.
     */
    private final Map<ResourceLocation, Map<String, Integer>> active = new LinkedHashMap<>();
    private final Set<ResourceLocation> completed = new LinkedHashSet<>();

    public QuestLog() {
    }

    private QuestLog(Map<ResourceLocation, Map<String, Integer>> active, List<ResourceLocation> completed) {
        active.forEach((quest, progress) -> this.active.put(quest, new HashMap<>(progress)));
        this.completed.addAll(completed);
    }

    public Set<ResourceLocation> active() {
        return Collections.unmodifiableSet(active.keySet());
    }

    public Set<ResourceLocation> completed() {
        return Collections.unmodifiableSet(completed);
    }

    int get(ResourceLocation quest, QuestObjective objective) {
        return active.getOrDefault(quest, Map.of()).getOrDefault(objective.key(), 0);
    }

    void set(ResourceLocation quest, QuestObjective objective, int value) {
        active.get(quest).put(objective.key(), value);
    }

    void start(ResourceLocation quest) {
        active.put(quest, new HashMap<>());
    }

    void complete(ResourceLocation quest) {
        active.remove(quest);
        completed.add(quest);
    }

    void forget(ResourceLocation quest) {
        active.remove(quest);
        completed.remove(quest);
    }
}
