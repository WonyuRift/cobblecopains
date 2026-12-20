package fr.cobblecopains.client;

import fr.cobblecopains.quest.QuestReward;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

import java.util.List;

import static fr.cobblecopains.client.ClientWorkshop.text;

/** Les récompenses dans un formulaire, une par ligne : celles de la quête, ou celles d'une réponse du joueur. */
final class RewardRows {
    private static final int ROW_HEIGHT = 21;
    private static final int TYPE_WIDTH = 78;
    private static final int COUNT_WIDTH = 36;
    private static final int BUTTON_WIDTH = 18;
    private static final int GAP = 4;

    private RewardRows() {
    }

    static void init(FormScreen form, List<QuestDraft.RewardDraft> rewards, int maxRows, Catalog catalog) {
        for (int i = 0; i < rewards.size(); i++) {
            initRow(form, rewards, rewards.get(i), form.top + i * ROW_HEIGHT, catalog);
        }
        form.editButton(text("add_reward"), form.left, form.top + rewards.size() * ROW_HEIGHT + 2, 150,
                () -> rewards.add(new QuestDraft.RewardDraft())).visible = rewards.size() < maxRows;
    }

    private static void initRow(FormScreen form, List<QuestDraft.RewardDraft> rewards, QuestDraft.RewardDraft row, int y, Catalog catalog) {
        form.cycle(null, (QuestReward.Type type) -> text("reward." + type.getSerializedName()), List.of(QuestReward.Type.values()), row.type,
                form.left, y, TYPE_WIDTH, type -> {
                    row.setType(type);
                    form.rebuild();
                });
        int removeX = form.right - BUTTON_WIDTH;
        form.editButton(Component.literal("X"), removeX, y, BUTTON_WIDTH, () -> rewards.remove(row));

        int x = form.left + TYPE_WIDTH + GAP;
        if (row.type == QuestReward.Type.COMMAND) {
            form.field(text("reward.command"), x, y + 1, removeX - GAP - x, QuestReward.MAX_COMMAND_LENGTH, row.command, typed -> row.command = typed)
                    .setTooltip(Tooltip.create(text("reward.command_tip")));
            return;
        }
        // De gauche à droite : c'est aussi l'ordre de la touche Tab
        int countX = removeX - GAP - COUNT_WIDTH;
        if (row.type == QuestReward.Type.ITEM) {
            form.itemIcon(row::item, x, y + 1);
            form.suggestBox(text("reward_hint"), x + 20, y + 1, countX - GAP - x - 20, catalog.items(), row.target);
        } else if (row.type == QuestReward.Type.POKEMON) {
            int shinyX = countX - GAP - BUTTON_WIDTH;
            form.suggestBox(text("team.pokemon"), x, y + 1, shinyX - GAP - x, catalog.species(), row.target);
            form.shinyButton(shinyX, y, row.shiny, chosen -> row.shiny = chosen);
        }
        Component countName = text(row.type == QuestReward.Type.POKEMON ? "team.level" : "count");
        form.numberField(countName, countX, y + 1, COUNT_WIDTH, 5, row.count, typed -> row.count = typed).setTooltip(Tooltip.create(countName));
    }
}
