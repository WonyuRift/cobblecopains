package fr.cobblecopains.client;

import fr.cobblecopains.quest.Quest;
import fr.cobblecopains.quest.QuestObjective;
import fr.cobblecopains.text.LocalizedText;
import fr.cobblecopains.workshop.WorkshopPayloads;
import fr.cobblecopains.workshop.WorkshopService;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static fr.cobblecopains.client.ClientWorkshop.text;

/** Créer ou modifier une quête. */
final class QuestFormScreen extends FormScreen {
    private static final int ROW_HEIGHT = 21;
    private static final int TYPE_WIDTH = 104;
    private static final int COUNT_WIDTH = 30;
    private static final int REMOVE_WIDTH = 18;
    private static final int GAP = 4;
    private static final int MOMENT_WIDTH = 116;
    private static final int MAX_COUNT = 999;
    /** La limite de Minecraft pour un objet enregistré. */
    private static final int MAX_REWARD_COUNT = 99;

    private static final class ObjectiveRow {
        private QuestObjective.Type type = QuestObjective.Type.CAPTURE;
        private SuggestBox.Pick target = new SuggestBox.Pick();
        private String count = "1";
        private Draft reply = new Draft(LocalizedText.EMPTY);
    }

    private static final class RewardRow {
        private SuggestBox.Pick item = new SuggestBox.Pick();
        private String count = "1";
        /** L'objet de départ. Un fichier écrit à la main peut lui donner un nom ou un enchantement, à garder. */
        private ItemStack original = ItemStack.EMPTY;
    }

    /** Un problème à montrer au lieu d'enregistrer. */
    private static final class InvalidException extends Exception {
        private final Component reason;

        private InvalidException(String key, Object... arguments) {
            super(key);
            reason = text("error." + key, arguments);
        }
    }

    private final Optional<ResourceLocation> id;
    private final List<Choice> npcs;
    private final List<Choice> quests;
    private final List<Choice> items = Choice.items();
    private final List<Choice> species = Choice.species();

    private final Draft title;
    private final Draft offer;
    private final Draft progress;
    private final Draft done;
    private SuggestBox.Pick giver = new SuggestBox.Pick();
    private final List<SuggestBox.Pick> requires = new ArrayList<>();
    private final List<ObjectiveRow> objectives = new ArrayList<>();
    private final List<RewardRow> rewards = new ArrayList<>();
    private int shownMoment;

    /** @param entry rien pour une nouvelle quête */
    QuestFormScreen(Screen parent, @Nullable WorkshopPayloads.QuestEntry entry, List<Choice> npcs, List<Choice> quests) {
        super(entry == null ? text("new_quest") : text("edit", WorkshopScreen.title(entry)), parent,
                List.of(text("tab.general"), text("tab.objectives"), text("tab.rewards"), text("tab.texts")));
        id = Optional.ofNullable(entry).map(WorkshopPayloads.QuestEntry::id);
        this.npcs = npcs;
        // Une quête ne peut pas s'attendre elle-même
        this.quests = quests.stream().filter(choice -> id.isEmpty() || !choice.id().equals(id.get())).toList();

        Quest.Texts texts = entry != null ? entry.quest().texts().orElseThrow()
                : new Quest.Texts(LocalizedText.EMPTY, LocalizedText.EMPTY, LocalizedText.EMPTY, LocalizedText.EMPTY);
        title = new Draft(texts.title());
        offer = new Draft(texts.offer());
        progress = new Draft(texts.progress());
        done = new Draft(texts.done());
        if (entry != null) {
            read(entry.quest());
        } else {
            objectives.add(new ObjectiveRow());
            rewards.add(new RewardRow());
        }
        while (requires.size() < WorkshopService.MAX_REQUIRES) {
            requires.add(new SuggestBox.Pick());
        }
    }

    private void read(Quest quest) {
        giver = SuggestBox.Pick.of(quest.npc(), npcs);
        quest.requires().forEach(required -> requires.add(SuggestBox.Pick.of(required, quests)));
        for (QuestObjective objective : quest.objectives()) {
            ObjectiveRow row = new ObjectiveRow();
            row.type = objective.type();
            row.count = Integer.toString(objective.count());
            switch (objective) {
                case QuestObjective.Talk talk -> {
                    row.target = SuggestBox.Pick.of(talk.npc(), npcs);
                    row.reply = new Draft(talk.reply());
                }
                case QuestObjective.Capture capture ->
                        capture.species().ifPresent(wanted -> row.target = SuggestBox.Pick.of(wanted, species));
                case QuestObjective.Bring bring ->
                        row.target = SuggestBox.Pick.of(BuiltInRegistries.ITEM.getKey(bring.item()), items);
                case QuestObjective.Battle battle -> {
                }
            }
            objectives.add(row);
        }
        for (ItemStack reward : quest.rewards()) {
            RewardRow row = new RewardRow();
            row.item = SuggestBox.Pick.of(BuiltInRegistries.ITEM.getKey(reward.getItem()), items);
            row.count = Integer.toString(reward.getCount());
            row.original = reward;
            rewards.add(row);
        }
    }

    @Override
    protected void initTab(int tab) {
        switch (tab) {
            case 0 -> initGeneral();
            case 1 -> initObjectives();
            case 2 -> initRewards();
            default -> initTexts();
        }
    }

    private void initGeneral() {
        int width = right - left;
        label(text("quest.title"), left, top);
        field(text("quest.title"), left, top + 10, width, WorkshopService.MAX_TITLE_LENGTH, title);

        label(text("quest.giver"), left, top + 32);
        suggestBox(text("quest.giver_hint"), left, top + 42, width, npcs, giver);

        label(text("quest.requires"), left, top + 64);
        for (int i = 0; i < requires.size(); i++) {
            suggestBox(text("quest.requires_hint"), left, top + 74 + i * 20, width, quests, requires.get(i));
        }
    }

    private void initObjectives() {
        int x = left + TYPE_WIDTH + GAP;
        for (int i = 0; i < objectives.size(); i++) {
            ObjectiveRow row = objectives.get(i);
            int y = top + i * ROW_HEIGHT;
            addRenderableWidget(CycleButton.<QuestObjective.Type>builder(type -> text("objective." + type.getSerializedName()))
                    .withValues(QuestObjective.Type.values()).withInitialValue(row.type).displayOnlyValue()
                    .create(left, y, TYPE_WIDTH, 18, text("objective.type"), (button, type) -> {
                        row.type = type;
                        row.target = new SuggestBox.Pick();
                        change();
                        rebuildWidgets();
                    }));
            List<Choice> choices = choices(row.type);
            if (!choices.isEmpty()) {
                suggestBox(text("objective." + row.type.getSerializedName() + "_hint"), x, y + 1, countX() - GAP - x, choices, row.target);
            }
            if (row.type != QuestObjective.Type.TALK) {
                numberField(text("count"), countX(), y + 1, COUNT_WIDTH, row.count, typed -> row.count = typed);
            }
            removeButton(y, () -> objectives.remove(row));
        }
        addButton(text("add_objective"), objectives.size(), WorkshopService.MAX_OBJECTIVES, () -> objectives.add(new ObjectiveRow()));
    }

    private List<Choice> choices(QuestObjective.Type type) {
        return switch (type) {
            case TALK -> npcs;
            case CAPTURE -> species;
            case ITEM -> items;
            case BATTLE -> List.of();
        };
    }

    private void initRewards() {
        for (int i = 0; i < rewards.size(); i++) {
            RewardRow row = rewards.get(i);
            int y = top + i * ROW_HEIGHT;
            addRenderableOnly((graphics, mouseX, mouseY, partialTick) -> {
                if (row.item.id() != null) {
                    graphics.renderFakeItem(new ItemStack(BuiltInRegistries.ITEM.get(row.item.id())), left, y + 1);
                }
            });
            suggestBox(text("reward_hint"), left + 20, y + 1, countX() - GAP - left - 20, items, row.item);
            numberField(text("count"), countX(), y + 1, COUNT_WIDTH, row.count, typed -> row.count = typed);
            removeButton(y, () -> rewards.remove(row));
        }
        addButton(text("add_reward"), rewards.size(), WorkshopService.MAX_REWARDS, () -> rewards.add(new RewardRow()));
    }

    private int countX() {
        return right - REMOVE_WIDTH - GAP - COUNT_WIDTH;
    }

    private void addButton(Component label, int rows, int maxRows, Runnable add) {
        button(label, left, top + rows * ROW_HEIGHT + 2, 150, () -> {
            add.run();
            change();
            rebuildWidgets();
        }).visible = rows < maxRows;
    }

    private void removeButton(int y, Runnable remove) {
        button(Component.literal("X"), right - REMOVE_WIDTH, y, REMOVE_WIDTH, () -> {
            remove.run();
            change();
            rebuildWidgets();
        });
    }

    /** À gauche, le moment de la quête. À droite, ce que dit le PNJ à ce moment. */
    private void initTexts() {
        List<Component> moments = new ArrayList<>(List.of(text("texts.offer"), text("texts.progress"), text("texts.done")));
        List<Draft> drafts = new ArrayList<>(List.of(offer, progress, done));
        List<Component> examples = new ArrayList<>(List.of(text("texts.offer_hint"),
                Component.translatable("cobblecopains.quest.default.progress"), Component.translatable("cobblecopains.quest.default.done")));
        for (ObjectiveRow row : objectives) {
            if (row.type == QuestObjective.Type.TALK && !row.target.isEmpty()) {
                moments.add(text("texts.reply", row.target.text()));
                drafts.add(row.reply);
                examples.add(Component.translatable("cobblecopains.quest.default.talk"));
            }
        }
        shownMoment = Math.min(shownMoment, drafts.size() - 1);
        for (int i = 0; i < moments.size(); i++) {
            int index = i;
            button(moments.get(i), left, top + i * 16, MOMENT_WIDTH, () -> {
                shownMoment = index;
                rebuildWidgets();
            }).active = i != shownMoment;
        }
        int x = left + MOMENT_WIDTH + 6;
        area(moments.get(shownMoment), examples.get(shownMoment), x, top, right - x, 144, drafts.get(shownMoment));
    }

    @Override
    protected void initSaveButtons(int y) {
        saveButton(text("save"), left, y, 120, this::save);
        cancelButton(right - 70, y, 70);
    }

    private void save() {
        try {
            Quest quest = write();
            submit(() -> PacketDistributor.sendToServer(new WorkshopPayloads.SaveQuest(id, quest)));
        } catch (InvalidException exception) {
            refuse(exception.reason);
        }
    }

    private Quest write() throws InvalidException {
        ResourceLocation npc = filled(giver, "quest_npc", "unknown_npc");
        List<ResourceLocation> required = new ArrayList<>();
        for (SuggestBox.Pick pick : requires) {
            if (!pick.isEmpty() && !required.contains(known(pick, "unknown_quest"))) {
                required.add(pick.id());
            }
        }
        List<QuestObjective> wanted = new ArrayList<>();
        for (ObjectiveRow row : objectives) {
            wanted.add(write(row));
        }
        List<ItemStack> given = new ArrayList<>();
        for (RewardRow row : rewards) {
            if (!row.item.isEmpty()) {
                ItemStack item = new ItemStack(BuiltInRegistries.ITEM.get(known(row.item, "unknown_item")));
                given.add((row.original.is(item.getItem()) ? row.original : item).copyWithCount(count(row.count, MAX_REWARD_COUNT)));
            }
        }
        return new Quest(npc, required, wanted, given,
                Optional.of(new Quest.Texts(title.toText(), offer.toText(), progress.toText(), done.toText())));
    }

    private static QuestObjective write(ObjectiveRow row) throws InvalidException {
        return switch (row.type) {
            case TALK -> new QuestObjective.Talk(filled(row.target, "objective_npc", "unknown_npc"), row.reply.toText());
            case CAPTURE -> new QuestObjective.Capture(
                    row.target.isEmpty() ? Optional.empty() : Optional.of(known(row.target, "unknown_species")), count(row.count, MAX_COUNT));
            case BATTLE -> new QuestObjective.Battle(count(row.count, MAX_COUNT));
            case ITEM -> new QuestObjective.Bring(
                    BuiltInRegistries.ITEM.get(filled(row.target, "objective_item", "unknown_item")), count(row.count, MAX_COUNT));
        };
    }

    private static ResourceLocation filled(SuggestBox.Pick pick, String emptyError, String unknownError) throws InvalidException {
        if (pick.isEmpty()) {
            throw new InvalidException(emptyError);
        }
        return known(pick, unknownError);
    }

    private static ResourceLocation known(SuggestBox.Pick pick, String error) throws InvalidException {
        if (pick.id() == null) {
            throw new InvalidException(error, pick.text());
        }
        return pick.id();
    }

    private static int count(String typed, int max) throws InvalidException {
        int count = typed.isEmpty() ? 0 : Integer.parseInt(typed);
        if (count < 1 || count > max) {
            throw new InvalidException("count", max);
        }
        return count;
    }
}
