package fr.cobblecopains.quest;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fr.cobblecopains.text.LocalizedText;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.StringRepresentable;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Une quête. Elle vient d'un fichier du mod, dans {@code data/cobblecopains/quests}, ou de l'atelier, en jeu.
 *
 * @param npc      le PNJ qui donne la quête
 * @param requires les quêtes à terminer avant celle-ci
 * @param steps    les étapes, dans l'ordre
 * @param rewards  ce que reçoit le joueur à la fin
 * @param texts    les textes écrits en jeu. Sans eux, ils viennent des fichiers de langue : voir {@link QuestTexts}
 */
public record Quest(ResourceLocation npc, List<ResourceLocation> requires, List<Step> steps, List<QuestReward> rewards,
                    Rules rules, Optional<Texts> texts) {
    /** La suite normale : l'étape d'après. */
    public static final int FOLLOWING = 0;
    /** La quête se termine. */
    public static final int END = -1;
    public static final int MAX_GROUP = 6;

    private static final Codec<Integer> NEXT_CODEC = Codec.either(ExtraCodecs.POSITIVE_INT, Codec.STRING.validate(word -> word.equals("end")
                    ? DataResult.success(word) : DataResult.error(() -> "« next » est un numéro d'étape ou « end »")))
            .xmap(either -> either.map(step -> step, word -> END), next -> next == END ? Either.right("end") : Either.left(next));

    private static final Codec<Quest> UNCHECKED_CODEC = File.CODEC.flatXmap(File::toQuest, quest -> DataResult.success(File.of(quest)));
    public static final Codec<Quest> CODEC = UNCHECKED_CODEC.validate(quest -> quest.problem()
            .map(problem -> DataResult.<Quest>error(() -> "étape " + problem.value() + " : " + problem.key()))
            .orElseGet(() -> DataResult.success(quest)));
    /** Sans vérification : une quête mal remplie doit donner un message à son auteur, pas le déconnecter. */
    public static final StreamCodec<RegistryFriendlyByteBuf, Quest> STREAM_CODEC = ByteBufCodecs.fromCodecWithRegistries(UNCHECKED_CODEC);

    /** Le titre et ce que dit le PNJ pour proposer la quête. */
    public record Texts(LocalizedText title, LocalizedText offer) {
    }

    /** Quand une quête terminée peut être refaite. */
    public enum Repeat implements StringRepresentable {
        NEVER("never"),
        ALWAYS("always"),
        /** Une fois par jour réel : elle revient à minuit, à l'heure du serveur. */
        DAILY("daily"),
        /** Une fois par semaine : elle revient le lundi. */
        WEEKLY("weekly");

        static final Codec<Repeat> CODEC = StringRepresentable.fromEnum(Repeat::values);

        private final String name;

        Repeat(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    /**
     * @param minutes le temps pour finir la quête, 0 sans limite. Il s'arrête quand le joueur est déconnecté
     * @param group   0 si chacun la fait seul. Sinon, un groupe avance ensemble, et c'est le nombre de joueurs qu'il faut au départ
     */
    public record Rules(Repeat repeat, int minutes, int group) {
        public static final Rules DEFAULT = new Rules(Repeat.NEVER, 0, 0);

        static final MapCodec<Rules> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Repeat.CODEC.optionalFieldOf("repeat", Repeat.NEVER).forGetter(Rules::repeat),
                ExtraCodecs.NON_NEGATIVE_INT.optionalFieldOf("time_limit", 0).forGetter(Rules::minutes),
                Codec.intRange(0, MAX_GROUP).optionalFieldOf("group", 0).forGetter(Rules::group)
        ).apply(instance, Rules::new));
    }

    /**
     * Une étape. Quand ses objectifs sont remplis, le joueur va voir un PNJ, ou la suite commence toute seule.
     *
     * @param npc      le PNJ à voir à la fin de l'étape. Vide : celui qui donne la quête
     * @param auto     vrai si la suite commence toute seule
     * @param next     l'étape suivante : son numéro à partir de 1, {@link #FOLLOWING} ou {@link #END}
     * @param choices  les réponses du joueur au PNJ, qui décident de la suite. Vide : pas de choix
     * @param progress ce que dit le PNJ tant que l'étape n'est pas finie
     * @param done     ce qu'il dit quand elle est finie
     */
    public record Step(List<QuestObjective> objectives, Optional<ResourceLocation> npc, boolean auto, int next,
                       List<Choice> choices, LocalizedText progress, LocalizedText done) {
        static final Codec<Step> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                QuestObjective.CODEC.listOf().optionalFieldOf("objectives", List.of()).forGetter(Step::objectives),
                ResourceLocation.CODEC.optionalFieldOf("npc").forGetter(Step::npc),
                Codec.BOOL.optionalFieldOf("auto", false).forGetter(Step::auto),
                NEXT_CODEC.optionalFieldOf("next", FOLLOWING).forGetter(Step::next),
                Choice.CODEC.listOf().optionalFieldOf("choices", List.of()).forGetter(Step::choices),
                LocalizedText.CODEC.optionalFieldOf("progress", LocalizedText.EMPTY).forGetter(Step::progress),
                LocalizedText.CODEC.optionalFieldOf("done", LocalizedText.EMPTY).forGetter(Step::done)
        ).apply(instance, Step::new));

        /** Une étape simple : des objectifs, puis retour au PNJ qui donne la quête. */
        public static Step of(List<QuestObjective> objectives, LocalizedText progress, LocalizedText done) {
            return new Step(objectives, Optional.empty(), false, FOLLOWING, List.of(), progress, done);
        }
    }

    /**
     * Une réponse du joueur à la fin d'une étape.
     *
     * @param label   ce qu'il répond
     * @param reply   ce que dit alors le PNJ
     * @param next    comme {@link Step#next}
     * @param rewards ce qu'il reçoit tout de suite, en plus de la récompense de la quête
     */
    public record Choice(LocalizedText label, LocalizedText reply, int next, List<QuestReward> rewards) {
        static final Codec<Choice> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                LocalizedText.CODEC.optionalFieldOf("label", LocalizedText.EMPTY).forGetter(Choice::label),
                LocalizedText.CODEC.optionalFieldOf("reply", LocalizedText.EMPTY).forGetter(Choice::reply),
                NEXT_CODEC.optionalFieldOf("next", FOLLOWING).forGetter(Choice::next),
                QuestReward.CODEC.listOf().optionalFieldOf("rewards", List.of()).forGetter(Choice::rewards)
        ).apply(instance, Choice::new));
    }

    /** L'étape d'un joueur. Si la quête a été raccourcie depuis, c'est la dernière. */
    public Step step(int index) {
        return steps.get(Math.min(index, steps.size() - 1));
    }

    /** Le PNJ à voir à la fin de l'étape. Vide si la suite commence toute seule. */
    public Optional<ResourceLocation> endNpc(Step step) {
        return step.auto() ? Optional.empty() : Optional.of(step.npc().orElse(npc));
    }

    /** La position de l'étape qui vient après, ou le nombre d'étapes si la quête se termine. */
    public int after(int index, int next) {
        return switch (next) {
            case END -> steps.size();
            case FOLLOWING -> Math.min(index + 1, steps.size());
            default -> Math.min(next - 1, steps.size());
        };
    }

    /** Tous les PNJ dont la quête a besoin. */
    public Stream<ResourceLocation> npcs() {
        return Stream.concat(Stream.of(npc), steps.stream().flatMap(step -> Stream.concat(step.npc().stream(),
                step.objectives().stream().flatMap(objective -> objective.wantedNpc().stream()))));
    }

    /** Tous les textes écrits dans la quête. */
    public Stream<LocalizedText> allTexts() {
        return Stream.concat(texts.stream().flatMap(written -> Stream.of(written.title(), written.offer())),
                steps.stream().flatMap(step -> Stream.of(Stream.of(step.progress(), step.done()),
                        step.objectives().stream().flatMap(QuestObjective::texts),
                        step.choices().stream().flatMap(choice -> Stream.of(choice.label(), choice.reply()))).flatMap(part -> part)));
    }

    /** Ce qui empêcherait la quête de fonctionner. */
    public Optional<QuestProblem> problem() {
        if (steps.isEmpty()) {
            return Optional.of(new QuestProblem("no_step", ""));
        }
        for (int i = 0; i < steps.size(); i++) {
            Step step = steps.get(i);
            String number = Integer.toString(i + 1);
            // Une étape sans objectif sert à poser une question : il faut quelqu'un pour la poser
            if (step.objectives().isEmpty() && (step.auto() || step.choices().isEmpty())) {
                return Optional.of(new QuestProblem("no_objective", number));
            }
            // Deux objectifs identiques avanceraient toujours ensemble, et compteraient deux fois les mêmes objets
            Set<String> keys = new HashSet<>();
            if (!step.objectives().stream().allMatch(objective -> keys.add(objective.key()))) {
                return Optional.of(new QuestProblem("same_objective", number));
            }
            if (step.auto() && !step.choices().isEmpty()) {
                return Optional.of(new QuestProblem("choice_without_npc", number));
            }
            // Revenir en arrière pourrait faire tourner une quête sans fin
            int own = i + 1;
            if (Stream.concat(Stream.of(step.next()), step.choices().stream().map(Choice::next))
                    .anyMatch(next -> next > 0 && (next <= own || next > steps.size()))) {
                return Optional.of(new QuestProblem("next_step", number));
            }
        }
        return Optional.empty();
    }

    /** Le fichier d'une quête. Une quête en une seule étape peut mettre ses objectifs et ses textes sans {@code steps}. */
    private record File(ResourceLocation npc, List<ResourceLocation> requires, List<QuestObjective> objectives, List<Step> steps,
                        List<QuestReward> rewards, Rules rules, Optional<FileTexts> texts) {
        private static final Codec<File> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                ResourceLocation.CODEC.fieldOf("npc").forGetter(File::npc),
                ResourceLocation.CODEC.listOf().optionalFieldOf("requires", List.of()).forGetter(File::requires),
                QuestObjective.CODEC.listOf().optionalFieldOf("objectives", List.of()).forGetter(File::objectives),
                Step.CODEC.listOf().optionalFieldOf("steps", List.of()).forGetter(File::steps),
                QuestReward.CODEC.listOf().optionalFieldOf("rewards", List.of()).forGetter(File::rewards),
                Rules.CODEC.forGetter(File::rules),
                FileTexts.CODEC.optionalFieldOf("texts").forGetter(File::texts)
        ).apply(instance, File::new));

        private static File of(Quest quest) {
            return new File(quest.npc, quest.requires, List.of(), quest.steps, quest.rewards, quest.rules,
                    quest.texts.map(texts -> new FileTexts(texts.title(), texts.offer(), LocalizedText.EMPTY, LocalizedText.EMPTY)));
        }

        private DataResult<Quest> toQuest() {
            if (!steps.isEmpty() && !objectives.isEmpty()) {
                return DataResult.error(() -> "Il faut « objectives » ou « steps », pas les deux");
            }
            List<Step> all = objectives.isEmpty() ? steps : List.of(Step.of(objectives,
                    texts.map(FileTexts::progress).orElse(LocalizedText.EMPTY), texts.map(FileTexts::done).orElse(LocalizedText.EMPTY)));
            return DataResult.success(new Quest(npc, requires, all, rewards, rules,
                    texts.map(written -> new Texts(written.title(), written.offer()))));
        }
    }

    /** @param progress avec {@code done}, les textes d'une quête en une seule étape */
    private record FileTexts(LocalizedText title, LocalizedText offer, LocalizedText progress, LocalizedText done) {
        private static final Codec<FileTexts> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                LocalizedText.CODEC.fieldOf("title").forGetter(FileTexts::title),
                LocalizedText.CODEC.fieldOf("offer").forGetter(FileTexts::offer),
                LocalizedText.CODEC.optionalFieldOf("progress", LocalizedText.EMPTY).forGetter(FileTexts::progress),
                LocalizedText.CODEC.optionalFieldOf("done", LocalizedText.EMPTY).forGetter(FileTexts::done)
        ).apply(instance, FileTexts::new));
    }
}
