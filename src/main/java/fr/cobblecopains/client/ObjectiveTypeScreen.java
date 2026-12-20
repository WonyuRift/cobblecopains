package fr.cobblecopains.client;

import fr.cobblecopains.quest.QuestObjective;
import net.minecraft.client.gui.components.Tooltip;

import java.util.List;
import java.util.function.Consumer;

import static fr.cobblecopains.client.ClientWorkshop.text;

/** Le choix du type d'un nouvel objectif. */
final class ObjectiveTypeScreen extends SubFormScreen {
    private static final int ROW_HEIGHT = 21;

    private final Consumer<QuestDraft.ObjectiveDraft> chosen;

    ObjectiveTypeScreen(FormScreen parent, Consumer<QuestDraft.ObjectiveDraft> chosen) {
        super(text("objective.choose"), parent, List.of());
        this.chosen = chosen;
    }

    @Override
    protected void initTab(int tab) {
        QuestObjective.Type[] types = QuestObjective.Type.values();
        int rows = (types.length + 1) / 2;
        int half = (right - left - GAP) / 2;
        for (int i = 0; i < types.length; i++) {
            QuestObjective.Type type = types[i];
            button(text("objective." + type.getSerializedName()), left + i / rows * (half + GAP), top + i % rows * ROW_HEIGHT, half,
                    () -> chosen.accept(new QuestDraft.ObjectiveDraft(type)))
                    .setTooltip(Tooltip.create(text("objective." + type.getSerializedName() + "_tip")));
        }
    }

    @Override
    protected void initSaveButtons(int y) {
        cancelButton(left, y, 120);
    }
}
