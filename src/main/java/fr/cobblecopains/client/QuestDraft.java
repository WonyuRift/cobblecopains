package fr.cobblecopains.client;

import fr.cobblecopains.quest.PokemonFilter;
import fr.cobblecopains.quest.Quest;
import fr.cobblecopains.quest.QuestObjective;
import fr.cobblecopains.quest.QuestReward;
import fr.cobblecopains.text.LocalizedText;
import fr.cobblecopains.workshop.WorkshopService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static fr.cobblecopains.client.ClientWorkshop.text;

/**
 * Une quête en cours d'écriture. Les formulaires la remplissent : elle peut donc être incomplète ou fausse, et
 * {@link #write} la vérifie.
 */
final class QuestDraft {
    static final int MAX_COUNT = 999;
    /** La limite de Minecraft pour un objet enregistré. */
    private static final int MAX_STACK = 99;
    private static final int MAX_EXPERIENCE = 99_999;
    private static final int MAX_LEVEL = 100;

    /** Un problème à montrer au lieu d'enregistrer. */
    static final class InvalidException extends Exception {
        private final Component reason;

        private InvalidException(String key, Object... arguments) {
            super(key);
            reason = text("error." + key, arguments);
        }

        Component reason() {
            return reason;
        }
    }

    final FormScreen.Draft title;
    final FormScreen.Draft offer;
    final SuggestBox.Pick giver;
    final List<SuggestBox.Pick> requires = new ArrayList<>();
    final List<StepDraft> steps = new ArrayList<>();
    final List<RewardDraft> rewards = new ArrayList<>();
    Quest.Repeat repeat;
    String minutes;
    int group;

    private QuestDraft(Quest.Texts texts, SuggestBox.Pick giver, Quest.Rules rules) {
        title = new FormScreen.Draft(texts.title());
        offer = new FormScreen.Draft(texts.offer());
        this.giver = giver;
        repeat = rules.repeat();
        minutes = rules.minutes() == 0 ? "" : Integer.toString(rules.minutes());
        group = rules.group();
    }

    static QuestDraft empty() {
        QuestDraft draft = new QuestDraft(new Quest.Texts(LocalizedText.EMPTY, LocalizedText.EMPTY), new SuggestBox.Pick(), Quest.Rules.DEFAULT);
        draft.steps.add(new StepDraft());
        draft.rewards.add(new RewardDraft());
        draft.fillRequires();
        return draft;
    }

    static QuestDraft read(Quest quest, Catalog catalog) {
        QuestDraft draft = new QuestDraft(quest.texts().orElseThrow(), SuggestBox.Pick.of(quest.npc(), catalog.npcs()), quest.rules());
        quest.requires().forEach(required -> draft.requires.add(SuggestBox.Pick.of(required, catalog.quests())));
        draft.fillRequires();
        quest.steps().forEach(step -> draft.steps.add(StepDraft.read(step, catalog)));
        for (int i = 0; i < quest.steps().size(); i++) {
            // Les étapes existent maintenant toutes : on peut relier chacune à sa suite
            Quest.Step step = quest.steps().get(i);
            StepDraft written = draft.steps.get(i);
            written.next.read(step.next(), draft.steps);
            for (int j = 0; j < step.choices().size(); j++) {
                written.choices.get(j).next.read(step.choices().get(j).next(), draft.steps);
            }
        }
        quest.rewards().forEach(reward -> draft.rewards.add(RewardDraft.read(reward, catalog)));
        return draft;
    }

    private void fillRequires() {
        while (requires.size() < WorkshopService.MAX_REQUIRES) {
            requires.add(new SuggestBox.Pick());
        }
    }

    Quest write() throws InvalidException {
        ResourceLocation npc = filled(giver, "quest_npc", "unknown_npc");
        List<ResourceLocation> required = new ArrayList<>();
        for (SuggestBox.Pick pick : requires) {
            if (!pick.isEmpty() && !required.contains(known(pick, "unknown_quest"))) {
                required.add(pick.id());
            }
        }
        List<Quest.Step> written = new ArrayList<>();
        for (StepDraft step : steps) {
            try {
                written.add(step.write(steps));
            } catch (InvalidException exception) {
                throw new InvalidException("in_step", written.size() + 1, exception.reason);
            }
        }
        int limit = minutes.isEmpty() ? 0 : number(minutes, 0, WorkshopService.MAX_MINUTES);
        return new Quest(npc, required, written, RewardDraft.write(rewards), new Quest.Rules(repeat, limit, group),
                Optional.of(new Quest.Texts(title.toText(), offer.toText())));
    }

    /** Ce qui vient après une étape ou une réponse. On retient l'étape et pas son numéro, qui peut changer. */
    static final class NextDraft {
        private boolean end;
        @Nullable
        private StepDraft step;

        private void read(int next, List<StepDraft> steps) {
            end = next == Quest.END;
            step = next > 0 && next <= steps.size() ? steps.get(next - 1) : null;
        }

        void set(int next, List<StepDraft> steps) {
            read(next, steps);
        }

        /** Comme dans {@link Quest.Step#next}. Une étape supprimée ou déplacée avant celle-ci ne peut plus être la suite. */
        int get(StepDraft from, List<StepDraft> steps) {
            return end ? Quest.END : step != null && steps.indexOf(step) > steps.indexOf(from) ? steps.indexOf(step) + 1 : Quest.FOLLOWING;
        }
    }

    static final class StepDraft {
        final List<ObjectiveDraft> objectives = new ArrayList<>();
        boolean auto;
        /** Vide : le PNJ qui donne la quête. */
        SuggestBox.Pick npc = new SuggestBox.Pick();
        final NextDraft next = new NextDraft();
        final List<ChoiceDraft> choices = new ArrayList<>();
        FormScreen.Draft progress = new FormScreen.Draft(LocalizedText.EMPTY);
        FormScreen.Draft done = new FormScreen.Draft(LocalizedText.EMPTY);

        private static StepDraft read(Quest.Step step, Catalog catalog) {
            StepDraft draft = new StepDraft();
            step.objectives().forEach(objective -> draft.objectives.add(ObjectiveDraft.read(objective, catalog)));
            draft.auto = step.auto();
            step.npc().ifPresent(npc -> draft.npc = SuggestBox.Pick.of(npc, catalog.npcs()));
            step.choices().forEach(choice -> draft.choices.add(ChoiceDraft.read(choice, catalog)));
            draft.progress = new FormScreen.Draft(step.progress());
            draft.done = new FormScreen.Draft(step.done());
            return draft;
        }

        private Quest.Step write(List<StepDraft> steps) throws InvalidException {
            List<QuestObjective> wanted = new ArrayList<>();
            for (ObjectiveDraft objective : objectives) {
                wanted.add(objective.write());
            }
            List<Quest.Choice> answers = new ArrayList<>();
            if (!auto) {
                for (ChoiceDraft choice : choices) {
                    answers.add(new Quest.Choice(choice.label.toText(), choice.reply.toText(), choice.next.get(this, steps), RewardDraft.write(choice.rewards)));
                }
            }
            Optional<ResourceLocation> seen = auto || npc.isEmpty() ? Optional.empty() : Optional.of(known(npc, "unknown_npc"));
            return new Quest.Step(wanted, seen, auto, next.get(this, steps), answers, progress.toText(), done.toText());
        }

        /** Les objectifs sur une ligne, pour la liste des étapes. */
        Component summary() {
            if (objectives.isEmpty()) {
                return text(choices.isEmpty() || auto ? "step.empty" : "step.question");
            }
            MutableComponent summary = Component.empty();
            for (int i = 0; i < objectives.size(); i++) {
                summary.append(i == 0 ? "" : ", ").append(objectives.get(i).summary());
            }
            return summary;
        }
    }

    static final class ObjectiveDraft {
        final QuestObjective.Type type;
        SuggestBox.Pick target = new SuggestBox.Pick();
        boolean shiny;
        String count = "1";
        String level = "";
        /** La réponse du PNJ, ou le nom de l'endroit. */
        FormScreen.Draft text = new FormScreen.Draft(LocalizedText.EMPTY);
        final String[] position = {"", "", ""};
        String radius = Integer.toString(QuestObjective.Reach.DEFAULT_RADIUS);

        ObjectiveDraft(QuestObjective.Type type) {
            this.type = type;
        }

        private static ObjectiveDraft read(QuestObjective objective, Catalog catalog) {
            ObjectiveDraft draft = new ObjectiveDraft(objective.type());
            List<Choice> choices = catalog.of(objective.type());
            draft.count = Integer.toString(objective.count());
            draft.shiny = objective.filter().shiny();
            objective.filter().species().or(() -> objective.filter().type().map(Catalog::typeId))
                    .ifPresent(wanted -> draft.target = SuggestBox.Pick.of(wanted, choices));
            objective.wantedNpc().ifPresent(npc -> draft.target = SuggestBox.Pick.of(npc, choices));
            switch (objective) {
                case QuestObjective.Talk talk -> draft.text = new FormScreen.Draft(talk.reply());
                case QuestObjective.Show show -> draft.level = show.level() == 1 ? "" : Integer.toString(show.level());
                case QuestObjective.Bring bring -> draft.target = SuggestBox.Pick.of(BuiltInRegistries.ITEM.getKey(bring.item()), choices);
                case QuestObjective.Craft craft -> draft.target = SuggestBox.Pick.of(BuiltInRegistries.ITEM.getKey(craft.item()), choices);
                case QuestObjective.Mine mine -> draft.target = SuggestBox.Pick.of(BuiltInRegistries.BLOCK.getKey(mine.block()), choices);
                case QuestObjective.Harvest harvest -> harvest.crop().ifPresent(crop ->
                        draft.target = SuggestBox.Pick.of(BuiltInRegistries.BLOCK.getKey(crop), choices));
                case QuestObjective.Biome biome -> draft.target = SuggestBox.Pick.of(biome.biome(), choices);
                case QuestObjective.Dimension dimension -> draft.target = SuggestBox.Pick.of(dimension.dimension(), choices);
                case QuestObjective.Reach place -> {
                    draft.text = new FormScreen.Draft(place.name());
                    draft.radius = Integer.toString(place.radius());
                    draft.setPlace(place.dimension(), place.pos(), choices);
                }
                default -> {
                }
            }
            return draft;
        }

        void setPlace(ResourceKey<Level> dimension, BlockPos pos, List<Choice> dimensions) {
            target = SuggestBox.Pick.of(dimension.location(), dimensions);
            position[0] = Integer.toString(pos.getX());
            position[1] = Integer.toString(pos.getY());
            position[2] = Integer.toString(pos.getZ());
        }

        private QuestObjective write() throws InvalidException {
            return switch (type) {
                case TALK -> new QuestObjective.Talk(filled(target, "objective_npc", "unknown_npc"), text.toText());
                case BATTLE -> new QuestObjective.Battle(optional(target, "unknown_npc"), count());
                case CAPTURE -> new QuestObjective.Capture(filter(), count());
                case EVOLVE -> new QuestObjective.Evolve(filter(), count());
                case DEFEAT -> new QuestObjective.Defeat(filter(), count());
                case SHOW -> new QuestObjective.Show(filter(), level.isEmpty() ? 1 : number(level, 1, MAX_LEVEL));
                case ITEM -> new QuestObjective.Bring(BuiltInRegistries.ITEM.get(filled(target, "objective_item", "unknown_item")), count());
                case CRAFT -> new QuestObjective.Craft(BuiltInRegistries.ITEM.get(filled(target, "objective_item", "unknown_item")), count());
                case MINE -> new QuestObjective.Mine(BuiltInRegistries.BLOCK.get(filled(target, "objective_block", "unknown_block")), count());
                case HARVEST -> new QuestObjective.Harvest(optional(target, "unknown_block").map(BuiltInRegistries.BLOCK::get), count());
                case FISH -> new QuestObjective.Fish(count());
                case BIOME -> new QuestObjective.Biome(filled(target, "objective_biome", "unknown_biome"));
                case DIMENSION -> new QuestObjective.Dimension(filled(target, "objective_dimension", "unknown_dimension"));
                case PLACE -> new QuestObjective.Reach(ResourceKey.create(Registries.DIMENSION,
                        filled(target, "objective_dimension", "unknown_dimension")), position(), number(radius, 1, MAX_COUNT), text.toText());
            };
        }

        private int count() throws InvalidException {
            return number(count, 1, MAX_COUNT);
        }

        private PokemonFilter filter() throws InvalidException {
            Optional<ResourceLocation> wanted = optional(target, "unknown_species");
            boolean isType = wanted.isPresent() && wanted.get().getNamespace().equals(Catalog.TYPE);
            return new PokemonFilter(isType ? Optional.empty() : wanted, isType ? wanted.map(ResourceLocation::getPath) : Optional.empty(), shiny);
        }

        private BlockPos position() throws InvalidException {
            try {
                return new BlockPos(Integer.parseInt(position[0]), Integer.parseInt(position[1]), Integer.parseInt(position[2]));
            } catch (NumberFormatException exception) {
                throw new InvalidException("position");
            }
        }

        boolean hasCount() {
            return switch (type) {
                case TALK, SHOW, PLACE, BIOME, DIMENSION -> false;
                default -> true;
            };
        }

        /** Par exemple « Capturer : Pikachu x3 ». */
        Component summary() {
            MutableComponent summary = text("objective." + type.getSerializedName()).copy();
            String name = type == QuestObjective.Type.PLACE && !text.toText().isBlank() ? text.toText().get(ClientWorkshop.language()) : target.text();
            if (!name.isBlank()) {
                summary = CommonComponents.optionNameValue(summary, shiny ? Component.translatable("cobblecopains.pokemon.shiny", name) : Component.literal(name));
            }
            if (!level.isEmpty()) {
                summary.append(" ").append(text("level_short", level));
            }
            return hasCount() && !count.equals("1") ? summary.append(" x" + count) : summary;
        }
    }

    static final class ChoiceDraft {
        FormScreen.Draft label = new FormScreen.Draft(LocalizedText.EMPTY);
        FormScreen.Draft reply = new FormScreen.Draft(LocalizedText.EMPTY);
        final NextDraft next = new NextDraft();
        final List<RewardDraft> rewards = new ArrayList<>();

        private static ChoiceDraft read(Quest.Choice choice, Catalog catalog) {
            ChoiceDraft draft = new ChoiceDraft();
            draft.label = new FormScreen.Draft(choice.label());
            draft.reply = new FormScreen.Draft(choice.reply());
            choice.rewards().forEach(reward -> draft.rewards.add(RewardDraft.read(reward, catalog)));
            return draft;
        }
    }

    static final class RewardDraft {
        QuestReward.Type type = QuestReward.Type.ITEM;
        SuggestBox.Pick target = new SuggestBox.Pick();
        /** Le nombre d'objets, le niveau du Pokémon ou les points d'expérience. */
        String count = "1";
        boolean shiny;
        String command = "";
        /** L'objet de départ. Un fichier écrit à la main peut lui donner un nom ou un enchantement, à garder. */
        private ItemStack original = ItemStack.EMPTY;

        void setType(QuestReward.Type type) {
            this.type = type;
            target = new SuggestBox.Pick();
            count = type == QuestReward.Type.POKEMON ? "5" : "1";
        }

        /** L'objet choisi, avec son nom et ses enchantements s'il en avait. */
        ItemStack item() {
            return target.toItem(original);
        }

        private boolean isEmpty() {
            return switch (type) {
                case ITEM, POKEMON -> target.isEmpty();
                case EXPERIENCE -> false;
                case COMMAND -> command.isBlank();
            };
        }

        private static RewardDraft read(QuestReward reward, Catalog catalog) {
            RewardDraft draft = new RewardDraft();
            draft.type = reward.type();
            switch (reward) {
                case QuestReward.Item item -> {
                    draft.target = SuggestBox.Pick.of(BuiltInRegistries.ITEM.getKey(item.stack().getItem()), catalog.items());
                    draft.count = Integer.toString(item.stack().getCount());
                    draft.original = item.stack();
                }
                case QuestReward.Pokemon pokemon -> {
                    draft.target = SuggestBox.Pick.of(pokemon.species(), catalog.species());
                    draft.count = Integer.toString(pokemon.level());
                    draft.shiny = pokemon.shiny();
                }
                case QuestReward.Experience experience -> draft.count = Integer.toString(experience.count());
                case QuestReward.Command command -> draft.command = command.command();
            }
            return draft;
        }

        private static List<QuestReward> write(List<RewardDraft> rewards) throws InvalidException {
            List<QuestReward> written = new ArrayList<>();
            for (RewardDraft reward : rewards) {
                // Une ligne vide n'est pas une erreur
                if (!reward.isEmpty()) {
                    written.add(reward.write());
                }
            }
            return written;
        }

        private QuestReward write() throws InvalidException {
            return switch (type) {
                case ITEM -> {
                    known(target, "unknown_item");
                    yield new QuestReward.Item(item().copyWithCount(number(count, 1, MAX_STACK)));
                }
                case POKEMON -> new QuestReward.Pokemon(known(target, "unknown_species"), number(count, 1, MAX_LEVEL), shiny);
                case EXPERIENCE -> new QuestReward.Experience(number(count, 1, MAX_EXPERIENCE));
                case COMMAND -> new QuestReward.Command(command.strip());
            };
        }
    }

    private static ResourceLocation filled(SuggestBox.Pick pick, String emptyError, String unknownError) throws InvalidException {
        if (pick.isEmpty()) {
            throw new InvalidException(emptyError);
        }
        return known(pick, unknownError);
    }

    private static Optional<ResourceLocation> optional(SuggestBox.Pick pick, String error) throws InvalidException {
        return pick.isEmpty() ? Optional.empty() : Optional.of(known(pick, error));
    }

    private static ResourceLocation known(SuggestBox.Pick pick, String error) throws InvalidException {
        if (pick.id() == null) {
            throw new InvalidException(error, pick.text());
        }
        return pick.id();
    }

    private static int number(String typed, int min, int max) throws InvalidException {
        int number = typed.isEmpty() ? min - 1 : Integer.parseInt(typed);
        if (number < min || number > max) {
            throw new InvalidException("count", min, max);
        }
        return number;
    }
}
