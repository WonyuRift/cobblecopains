package fr.cobblecopains.client;

import fr.cobblecopains.workshop.WorkshopService;

import java.util.List;

import static fr.cobblecopains.client.ClientWorkshop.text;

/** Une réponse que le joueur peut donner au PNJ à la fin d'une étape. */
final class ChoiceFormScreen extends SubFormScreen {
    private final QuestDraft quest;
    private final QuestDraft.StepDraft step;
    private final QuestDraft.ChoiceDraft choice;
    private final Catalog catalog;

    ChoiceFormScreen(FormScreen parent, QuestDraft quest, QuestDraft.StepDraft step, QuestDraft.ChoiceDraft choice, Catalog catalog) {
        super(text("choice"), parent, List.of(text("tab.general"), text("tab.rewards")));
        this.quest = quest;
        this.step = step;
        this.choice = choice;
        this.catalog = catalog;
    }

    @Override
    protected void initTab(int tab) {
        if (tab == 1) {
            RewardRows.init(this, choice.rewards, WorkshopService.MAX_CHOICE_REWARDS, catalog);
            return;
        }
        int width = right - left;
        label(text("choice.label"), left, top);
        field(text("choice.label"), left, top + 10, width, WorkshopService.MAX_LABEL_LENGTH, choice.label);
        label(text("choice.reply"), left, top + 32);
        area(text("choice.reply"), text("choice.reply_hint"), left, top + 42, width, 62, choice.reply);
        StepFormScreen.nextButton(this, quest, step, choice.next, top + 120);
    }
}
