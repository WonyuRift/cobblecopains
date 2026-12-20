package fr.cobblecopains.quest;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/** L'avancement d'un joueur, enregistré avec lui. Les règles sont dans {@link QuestService}. */
public final class QuestLog {
    /** Avant les quêtes répétables, la date de fin n'était pas enregistrée. */
    private static final Codec<Map<ResourceLocation, Long>> COMPLETED_CODEC = Codec.withAlternative(
            Codec.unboundedMap(ResourceLocation.CODEC, Codec.LONG), ResourceLocation.CODEC.listOf(),
            ids -> ids.stream().distinct().collect(Collectors.toMap(id -> id, id -> 0L)));

    public static final Codec<QuestLog> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.unboundedMap(ResourceLocation.CODEC, Active.CODEC).lenientOptionalFieldOf("active", Map.of()).forGetter(log -> log.active),
            COMPLETED_CODEC.optionalFieldOf("completed", Map.of()).forGetter(log -> log.completed),
            ResourceLocation.CODEC.optionalFieldOf("tracked").forGetter(QuestLog::tracked)
    ).apply(instance, QuestLog::new));

    /** Une quête en cours. */
    static final class Active {
        private static final int NOTHING = -1;
        private static final Codec<Map<String, Integer>> PROGRESS_CODEC = Codec.unboundedMap(Codec.STRING, Codec.INT);
        /** Avant les étapes, seul l'avancement des objectifs était enregistré. */
        private static final Codec<Active> CODEC = Codec.withAlternative(RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.fieldOf("step").forGetter(active -> active.step),
                PROGRESS_CODEC.fieldOf("progress").forGetter(active -> active.progress),
                Codec.INT.optionalFieldOf("seconds_left", NOTHING).forGetter(active -> active.secondsLeft),
                Codec.INT.optionalFieldOf("last_step", NOTHING).forGetter(active -> active.lastStep),
                Codec.INT.optionalFieldOf("last_choice", NOTHING).forGetter(active -> active.lastChoice)
        ).apply(instance, Active::new)), PROGRESS_CODEC, progress -> new Active(0, progress, NOTHING, NOTHING, NOTHING));

        private int step;
        /**
         * L'avancement de chaque objectif de l'étape, sous le nom {@link QuestObjective#key()}. Une quête peut donc être
         * modifiée pendant qu'un joueur la fait : les objectifs gardés ne bougent pas.
         */
        private final Map<String, Integer> progress;
        private int secondsLeft;
        /** L'étape terminée juste avant, et la réponse choisie à ce moment : c'est la suite de l'histoire dans le journal. */
        private int lastStep;
        private int lastChoice;

        private Active(int step, Map<String, Integer> progress, int secondsLeft, int lastStep, int lastChoice) {
            this.step = Math.max(step, 0);
            this.progress = new HashMap<>(progress);
            this.secondsLeft = secondsLeft;
            this.lastStep = lastStep;
            this.lastChoice = lastChoice;
        }

        Active(int secondsLeft) {
            this(0, Map.of(), secondsLeft, NOTHING, NOTHING);
        }

        Active copy() {
            return new Active(step, progress, secondsLeft, lastStep, lastChoice);
        }

        int step() {
            return step;
        }

        int get(QuestObjective objective) {
            return progress.getOrDefault(objective.key(), 0);
        }

        void set(QuestObjective objective, int value) {
            progress.put(objective.key(), value);
        }

        void moveTo(int step, int choice) {
            lastStep = this.step;
            lastChoice = choice;
            this.step = step;
            progress.clear();
        }

        int lastStep() {
            return lastStep;
        }

        int lastChoice() {
            return lastChoice;
        }

        boolean isTimed() {
            return secondsLeft >= 0;
        }

        int secondsLeft() {
            return secondsLeft;
        }

        /** @return vrai s'il ne reste plus de temps */
        boolean tickSecond() {
            return isTimed() && --secondsLeft <= 0;
        }
    }

    private final Map<ResourceLocation, Active> active = new LinkedHashMap<>();
    /** Les quêtes terminées, avec la date de la dernière fois, en millisecondes. */
    private final Map<ResourceLocation, Long> completed = new LinkedHashMap<>();
    @Nullable
    private ResourceLocation tracked;

    public QuestLog() {
    }

    private QuestLog(Map<ResourceLocation, Active> active, Map<ResourceLocation, Long> completed, Optional<ResourceLocation> tracked) {
        this.active.putAll(active);
        this.completed.putAll(completed);
        this.tracked = tracked.orElse(null);
    }

    public Set<ResourceLocation> active() {
        return Collections.unmodifiableSet(active.keySet());
    }

    public Set<ResourceLocation> completed() {
        return Collections.unmodifiableSet(completed.keySet());
    }

    /** La quête montrée à l'écran. */
    public Optional<ResourceLocation> tracked() {
        return Optional.ofNullable(tracked);
    }

    @Nullable
    Active get(ResourceLocation quest) {
        return active.get(quest);
    }

    long completedAt(ResourceLocation quest) {
        return completed.getOrDefault(quest, 0L);
    }

    void start(ResourceLocation quest, Active state) {
        active.put(quest, state);
        if (tracked == null) {
            tracked = quest;
        }
    }

    void complete(ResourceLocation quest, long now) {
        stop(quest);
        completed.remove(quest);
        completed.put(quest, now);
    }

    /** Abandonne la quête, sans oublier qu'elle a déjà été terminée une autre fois. */
    void stop(ResourceLocation quest) {
        active.remove(quest);
        if (quest.equals(tracked)) {
            List<ResourceLocation> others = List.copyOf(active.keySet());
            tracked = others.isEmpty() ? null : others.getLast();
        }
    }

    void forget(ResourceLocation quest) {
        stop(quest);
        completed.remove(quest);
    }

    void track(@Nullable ResourceLocation quest) {
        tracked = quest;
    }
}
