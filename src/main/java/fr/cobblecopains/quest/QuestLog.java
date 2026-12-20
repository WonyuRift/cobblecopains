package fr.cobblecopains.quest;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** L'avancement d'un joueur, enregistré avec lui. Les règles sont dans {@link QuestService}. */
public final class QuestLog {
    public static final Codec<QuestLog> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.unboundedMap(ResourceLocation.CODEC, Codec.INT.listOf()).optionalFieldOf("active", Map.of()).forGetter(log -> log.active),
            ResourceLocation.CODEC.listOf().optionalFieldOf("completed", List.of()).forGetter(log -> List.copyOf(log.completed))
    ).apply(instance, QuestLog::new));

    /** Pour chaque quête en cours, l'avancement de chaque objectif dans l'ordre du fichier. */
    private final Map<ResourceLocation, List<Integer>> active = new LinkedHashMap<>();
    private final Set<ResourceLocation> completed = new LinkedHashSet<>();

    public QuestLog() {
    }

    private QuestLog(Map<ResourceLocation, List<Integer>> active, List<ResourceLocation> completed) {
        active.forEach((quest, progress) -> this.active.put(quest, new ArrayList<>(progress)));
        this.completed.addAll(completed);
    }

    public Set<ResourceLocation> active() {
        return Collections.unmodifiableSet(active.keySet());
    }

    public Set<ResourceLocation> completed() {
        return Collections.unmodifiableSet(completed);
    }

    int get(ResourceLocation quest, int objective) {
        List<Integer> progress = active.get(quest);
        // Le fichier de la quête a pu gagner des objectifs depuis que le joueur l'a commencée
        return progress != null && objective < progress.size() ? progress.get(objective) : 0;
    }

    void set(ResourceLocation quest, int objective, int value) {
        List<Integer> progress = active.get(quest);
        while (progress.size() <= objective) {
            progress.add(0);
        }
        progress.set(objective, value);
    }

    void start(ResourceLocation quest) {
        active.put(quest, new ArrayList<>());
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
