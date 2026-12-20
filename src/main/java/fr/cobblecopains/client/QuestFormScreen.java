package fr.cobblecopains.client;

import fr.cobblecopains.quest.Quest;
import fr.cobblecopains.workshop.WorkshopPayloads;
import fr.cobblecopains.workshop.WorkshopService;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

import static fr.cobblecopains.client.ClientWorkshop.text;

/** Créer ou modifier une quête. Chaque étape a son propre écran : {@link StepFormScreen}. */
final class QuestFormScreen extends FormScreen {
    private static final int GAP = 4;

    private final Optional<ResourceLocation> id;
    private final Catalog catalog;
    private final QuestDraft draft;
    @Nullable
    private QuestDraft.StepDraft selected;

    /** @param entry rien pour une nouvelle quête */
    QuestFormScreen(Screen parent, @Nullable WorkshopPayloads.QuestEntry entry, List<Choice> npcs, List<Choice> quests) {
        super(entry == null ? text("new_quest") : text("edit", WorkshopScreen.title(entry)), parent,
                List.of(text("tab.general"), text("tab.steps"), text("tab.rewards"), text("tab.rules")));
        id = Optional.ofNullable(entry).map(WorkshopPayloads.QuestEntry::id);
        // Une quête ne peut pas s'attendre elle-même
        catalog = Catalog.of(npcs, quests.stream().filter(choice -> id.isEmpty() || !choice.id().equals(id.get())).toList());
        draft = entry == null ? QuestDraft.empty() : QuestDraft.read(entry.quest(), catalog);
    }

    @Override
    protected void initTab(int tab) {
        switch (tab) {
            case 0 -> initGeneral();
            case 1 -> initSteps();
            case 2 -> RewardRows.init(this, draft.rewards, WorkshopService.MAX_REWARDS, catalog);
            default -> initRules();
        }
    }

    private void initGeneral() {
        int width = right - left;
        label(text("quest.title"), left, top);
        field(text("quest.title"), left, top + 10, width, WorkshopService.MAX_TITLE_LENGTH, draft.title);

        label(text("quest.giver"), left, top + 32);
        suggestBox(text("quest.giver_hint"), left, top + 42, width, catalog.npcs(), draft.giver);

        label(text("quest.offer"), left, top + 64);
        area(text("quest.offer"), text("quest.offer_hint"), left, top + 74, width, 62, draft.offer);
    }

    private void initSteps() {
        int y = height - 66;
        int quarter = (right - left - GAP * 3) / 4;
        Button edit = button(text("modify"), left + quarter + GAP, y, quarter, this::openStep);
        Button up = editButton(text("step.up"), left + (quarter + GAP) * 2, y, quarter, () ->
                Collections.swap(draft.steps, draft.steps.indexOf(selected), draft.steps.indexOf(selected) - 1));
        Button remove = editButton(text("delete"), left + (quarter + GAP) * 3, y, quarter, () -> draft.steps.remove(selected));
        editButton(text("step.add"), left, y, quarter, () -> {
            selected = new QuestDraft.StepDraft();
            draft.steps.add(selected);
        }).active = draft.steps.size() < WorkshopService.MAX_STEPS;
        if (!draft.steps.contains(selected)) {
            selected = draft.steps.isEmpty() ? null : draft.steps.getFirst();
        }

        Runnable update = () -> {
            edit.active = selected != null;
            up.active = draft.steps.indexOf(selected) > 0;
            remove.active = draft.steps.size() > 1;
        };
        LineList<QuestDraft.StepDraft> list = addRenderableWidget(new LineList<>(minecraft, left, top, right - left, y - 4 - top, step -> {
            selected = step;
            update.run();
        }, this::openStep));
        for (int i = 0; i < draft.steps.size(); i++) {
            QuestDraft.StepDraft step = draft.steps.get(i);
            list.add(step, text("step.number", i + 1), 0xFFFFFF, step.summary(), LineList.GRAY, next(step).getString());
        }
        list.select(selected);
        update.run();
    }

    private void openStep() {
        if (selected != null) {
            minecraft.setScreen(new StepFormScreen(this, draft, selected, catalog));
        }
    }

    /** Ce qui vient après cette étape, quand ce n'est pas la suivante. */
    private Component next(QuestDraft.StepDraft step) {
        if (!step.auto && !step.choices.isEmpty()) {
            return text("step.choices", step.choices.size());
        }
        int next = step.next.get(step, draft.steps);
        return next == Quest.FOLLOWING ? Component.empty() : StepFormScreen.nextName(next);
    }

    private void initRules() {
        int width = right - left;
        int half = (width - GAP) / 2;
        label(text("quest.requires"), left, top);
        for (int i = 0; i < draft.requires.size(); i++) {
            suggestBox(text("quest.requires_hint"), left, top + 10 + i * 20, width, catalog.quests(), draft.requires.get(i));
        }
        cycle(text("rules.repeat"), (Quest.Repeat repeat) -> text("rules.repeat." + repeat.getSerializedName()), List.of(Quest.Repeat.values()),
                draft.repeat, left, top + 76, width, repeat -> draft.repeat = repeat);
        cycle(text("rules.group"), (Integer group) -> text(group < 2 ? "rules.group." + group : "rules.group.many", group),
                IntStream.rangeClosed(0, Quest.MAX_GROUP).boxed().toList(), draft.group, left, top + 98, width, group -> draft.group = group)
                .setTooltip(Tooltip.create(text("rules.group_tip")));
        label(text("rules.minutes"), left, top + 124);
        numberField(text("rules.minutes"), right - 40, top + 120, 40, draft.minutes, typed -> draft.minutes = typed)
                .setTooltip(Tooltip.create(text("rules.minutes_tip")));
    }

    @Override
    protected void initSaveButtons(int y) {
        saveButton(text("save"), left, y, 120, this::save);
        cancelButton(right - 70, y, 70);
    }

    private void save() {
        try {
            Quest quest = draft.write();
            submit(() -> PacketDistributor.sendToServer(new WorkshopPayloads.SaveQuest(id, quest)));
        } catch (QuestDraft.InvalidException exception) {
            refuse(exception.reason());
        }
    }
}
