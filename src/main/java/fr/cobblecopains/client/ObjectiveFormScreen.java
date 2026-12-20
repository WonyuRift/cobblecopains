package fr.cobblecopains.client;

import fr.cobblecopains.quest.QuestObjective;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;

import java.util.List;
import java.util.function.Consumer;

import static fr.cobblecopains.client.ClientWorkshop.text;

/** Un objectif : ce qu'il faut viser, combien de fois, et ses textes. Les champs dépendent du type. */
final class ObjectiveFormScreen extends SubFormScreen {
    private static final int NUMBER_WIDTH = 40;
    private static final int PLACE_NAME_LENGTH = 50;
    private static final String[] AXES = {"X", "Y", "Z"};

    private final QuestDraft.ObjectiveDraft objective;
    private final Catalog catalog;

    ObjectiveFormScreen(FormScreen parent, QuestDraft.ObjectiveDraft objective, Catalog catalog) {
        super(text("objective." + objective.type.getSerializedName()), parent, List.of());
        this.objective = objective;
        this.catalog = catalog;
    }

    @Override
    protected void initTab(int tab) {
        String name = objective.type.getSerializedName();
        int width = right - left;
        int y = top - 22;
        for (var line : font.split(text("objective." + name + "_tip"), width - 60)) {
            int lineY = y;
            addRenderableOnly((graphics, mouseX, mouseY, partialTick) -> graphics.drawString(font, line, left, lineY, 0xD0D0D0));
            y += 10;
        }
        y = top + 4;
        if (objective.type == QuestObjective.Type.PLACE) {
            initPlace(y, width);
            return;
        }

        List<Choice> choices = catalog.of(objective.type);
        if (!choices.isEmpty()) {
            boolean pokemon = choices == catalog.pokemon();
            label(text("objective." + name + "_target"), left, y);
            suggestBox(text("objective." + name + "_hint"), left, y + 10, pokemon ? width - 22 : width, choices, objective.target);
            if (pokemon) {
                shinyButton(right - 18, y + 9, objective.shiny, chosen -> objective.shiny = chosen);
            }
            y += 34;
        }
        if (objective.hasCount()) {
            number("count", y, objective.count, typed -> objective.count = typed);
        } else if (objective.type == QuestObjective.Type.SHOW) {
            number("objective.level", y, objective.level, typed -> objective.level = typed);
        } else if (objective.type == QuestObjective.Type.TALK) {
            label(text("objective.reply"), left, y);
            area(text("objective.reply"), Component.translatable("cobblecopains.quest.default.talk"), left, y + 10, width, 60, objective.text);
        } else if (objective.type == QuestObjective.Type.BIOME) {
            editButton(text("objective.biome_here"), left, y, 150, () -> minecraft.level.getBiome(minecraft.player.blockPosition()).unwrapKey()
                    .map(ResourceKey::location).ifPresent(biome -> objective.target = SuggestBox.Pick.of(biome, catalog.biomes())));
        }
    }

    private void number(String name, int y, String value, Consumer<String> change) {
        label(text(name), left, y + 4);
        numberField(text(name), right - NUMBER_WIDTH, y, NUMBER_WIDTH, value, change);
    }

    private void initPlace(int y, int width) {
        label(text("objective.place_name"), left, y);
        field(text("objective.place_name"), left, y + 10, width, PLACE_NAME_LENGTH, objective.text)
                .setTooltip(Tooltip.create(text("objective.place_name_tip")));

        editButton(text("objective.place_here"), left, y + 32, width, () -> objective.setPlace(minecraft.level.dimension(),
                minecraft.player.blockPosition(), catalog.dimensions()));
        int third = (width - GAP * 2) / 3;
        for (int i = 0; i < AXES.length; i++) {
            int axis = i;
            int x = left + i * (third + GAP);
            label(Component.literal(AXES[i]), x, y + 60);
            EditBox field = field(Component.literal(AXES[i]), x + 10, y + 56, third - 10, 9, objective.position[i],
                    typed -> objective.position[axis] = typed);
            field.setFilter(typed -> typed.matches("-?\\d*"));
        }
        label(text("objective.dimension_target"), left, y + 78);
        suggestBox(text("objective.dimension_hint"), left, y + 88, width, catalog.dimensions(), objective.target);
        number("objective.radius", y + 110, objective.radius, typed -> objective.radius = typed);
    }
}
