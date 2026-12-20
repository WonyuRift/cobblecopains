package fr.cobblecopains.client;

import fr.cobblecopains.quest.Quest;
import fr.cobblecopains.quest.QuestTexts;
import fr.cobblecopains.workshop.WorkshopService;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

import static fr.cobblecopains.client.ClientWorkshop.text;

/** Une étape d'une quête : ses objectifs, comment elle se termine, les réponses du joueur et les textes. */
final class StepFormScreen extends SubFormScreen {
    private static final int ROW_HEIGHT = 20;

    private final QuestDraft quest;
    private final QuestDraft.StepDraft step;
    private final Catalog catalog;

    StepFormScreen(FormScreen parent, QuestDraft quest, QuestDraft.StepDraft step, Catalog catalog) {
        super(text("step.number", quest.steps.indexOf(step) + 1), parent,
                List.of(text("tab.objectives"), text("tab.end"), text("tab.choices"), text("tab.texts")));
        this.quest = quest;
        this.step = step;
        this.catalog = catalog;
    }

    @Override
    protected void initTab(int tab) {
        switch (tab) {
            case 0 -> initObjectives();
            case 1 -> initEnd();
            case 2 -> initChoices();
            default -> initTexts();
        }
    }

    private void initObjectives() {
        for (int i = 0; i < step.objectives.size(); i++) {
            QuestDraft.ObjectiveDraft objective = step.objectives.get(i);
            int y = top + i * ROW_HEIGHT;
            button(objective.summary(), left, y, right - left - REMOVE_WIDTH - GAP, () -> openObjective(objective));
            editButton(Component.literal("X"), right - REMOVE_WIDTH, y, REMOVE_WIDTH, () -> step.objectives.remove(objective));
        }
        button(text("add_objective"), left, top + step.objectives.size() * ROW_HEIGHT + 2, 150, () ->
                minecraft.setScreen(new ObjectiveTypeScreen(this, objective -> {
                    step.objectives.add(objective);
                    change();
                    openObjective(objective);
                }))).visible = step.objectives.size() < WorkshopService.MAX_OBJECTIVES;
    }

    private void openObjective(QuestDraft.ObjectiveDraft objective) {
        minecraft.setScreen(new ObjectiveFormScreen(this, objective, catalog));
    }

    private void initEnd() {
        int width = right - left;
        cycle(text("step.end"), (Boolean auto) -> text(auto ? "step.end.auto" : "step.end.npc"), List.of(false, true), step.auto,
                left, top, width, auto -> {
                    step.auto = auto;
                    rebuild();
                });
        int y = top + 26;
        if (!step.auto) {
            label(text("step.npc"), left, y);
            suggestBox(quest.giver.isEmpty() ? text("step.npc_giver") : Component.literal(quest.giver.text()), left, y + 10, width, catalog.npcs(), step.npc);
            y += 34;
        }
        if (step.auto || step.choices.isEmpty()) {
            nextButton(this, quest, step, step.next, y);
        } else {
            label(text("step.next_by_choice"), left, y);
        }
    }

    /** Le bouton « Ensuite », aussi utilisé pour la réponse du joueur. */
    static void nextButton(FormScreen form, QuestDraft quest, QuestDraft.StepDraft step, QuestDraft.NextDraft next, int y) {
        List<Integer> values = new ArrayList<>(List.of(Quest.FOLLOWING));
        for (int number = quest.steps.indexOf(step) + 2; number <= quest.steps.size(); number++) {
            values.add(number);
        }
        values.add(Quest.END);
        form.cycle(text("step.next"), StepFormScreen::nextName, values, next.get(step, quest.steps), form.left, y, form.right - form.left,
                chosen -> next.set(chosen, quest.steps)).setTooltip(Tooltip.create(text("step.next_tip")));
    }

    static Component nextName(int next) {
        return switch (next) {
            case Quest.END -> text("step.next.end");
            case Quest.FOLLOWING -> text("step.next.following");
            default -> text("step.number", next);
        };
    }

    private void initChoices() {
        if (step.auto) {
            label(text("choice.needs_npc"), left, top);
            return;
        }
        label(text("choice.about"), left, top);
        for (int i = 0; i < step.choices.size(); i++) {
            QuestDraft.ChoiceDraft choice = step.choices.get(i);
            int y = top + 14 + i * ROW_HEIGHT;
            String label = choice.label.toText().get(ClientWorkshop.language());
            button(label.isEmpty() ? text("choice.empty") : Component.literal(label), left, y, right - left - REMOVE_WIDTH - GAP,
                    () -> openChoice(choice));
            editButton(Component.literal("X"), right - REMOVE_WIDTH, y, REMOVE_WIDTH, () -> step.choices.remove(choice));
        }
        button(text("choice.add"), left, top + 16 + step.choices.size() * ROW_HEIGHT, 150, () -> {
            QuestDraft.ChoiceDraft added = new QuestDraft.ChoiceDraft();
            step.choices.add(added);
            change();
            openChoice(added);
        }).visible = step.choices.size() < WorkshopService.MAX_CHOICES;
    }

    private void openChoice(QuestDraft.ChoiceDraft choice) {
        minecraft.setScreen(new ChoiceFormScreen(this, quest, step, choice, catalog));
    }

    private void initTexts() {
        int width = right - left;
        label(text(step.auto ? "texts.progress_giver" : "texts.progress"), left, top);
        area(text("texts.progress"), Component.translatable("cobblecopains.quest.default.progress"), left, top + 10, width, 54, step.progress);
        label(text(step.auto ? "texts.done_auto" : "texts.done"), left, top + 70);
        area(text("texts.done"), step.auto ? text("texts.done_auto_hint") : QuestTexts.defaultDone(!step.choices.isEmpty()),
                left, top + 80, width, 54, step.done);
    }
}
