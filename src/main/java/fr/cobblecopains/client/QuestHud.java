package fr.cobblecopains.client;

import com.cobblemon.mod.common.client.CobblemonClient;
import fr.cobblecopains.quest.Journal;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;

/** La quête suivie, sur le côté droit de l'écran. Style neutre, en attendant le sondage. */
final class QuestHud {
    private static final int MAX_WIDTH = 140;
    private static final int MARGIN = 4;
    private static final int LINE_HEIGHT = 10;
    /** Sous les effets de potion. */
    private static final int TOP = 56;
    private static final int BACKGROUND = 0x80000000;

    static final int TITLE_COLOR = 0xFFD36B;
    static final int TEXT_COLOR = 0xE8E8E8;
    static final int DONE_COLOR = 0x7FD67F;

    private record Line(FormattedCharSequence text, int color) {
    }

    private QuestHud() {
    }

    static void render(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        // Pendant un combat ou un dialogue, Cobblemon a besoin de cette place
        boolean busy = minecraft.screen != null && !(minecraft.screen instanceof ChatScreen);
        if (busy || minecraft.options.hideGui || minecraft.getDebugOverlay().showDebugScreen() || CobblemonClient.INSTANCE.getBattle() != null) {
            return;
        }
        ClientJournal.tracked().ifPresent(entry -> render(graphics, minecraft.font, entry));
    }

    private static void render(GuiGraphics graphics, Font font, Journal.Entry entry) {
        int maxWidth = Math.min(MAX_WIDTH, graphics.guiWidth() / 3);
        List<Line> lines = new ArrayList<>();
        add(lines, font, entry.title(), maxWidth, TITLE_COLOR);
        for (Journal.Line objective : entry.lines()) {
            add(lines, font, describe(objective), maxWidth, objective.isDone() ? DONE_COLOR : TEXT_COLOR);
        }
        if (entry.ready() && entry.see().isPresent()) {
            add(lines, font, Component.translatable("cobblecopains.quest.see", entry.see().get()), maxWidth, DONE_COLOR);
        }
        ClientJournal.timeLeft(entry).ifPresent(time ->
                add(lines, font, Component.translatable("cobblecopains.journal.time_left", time), maxWidth, TITLE_COLOR));

        int width = lines.stream().mapToInt(line -> font.width(line.text())).max().orElse(0);
        int left = graphics.guiWidth() - MARGIN - width - MARGIN;
        graphics.fill(left - MARGIN, TOP - MARGIN, graphics.guiWidth() - MARGIN + 1, TOP + lines.size() * LINE_HEIGHT + 2, BACKGROUND);
        for (int i = 0; i < lines.size(); i++) {
            graphics.drawString(font, lines.get(i).text(), left, TOP + i * LINE_HEIGHT, lines.get(i).color());
        }
    }

    private static void add(List<Line> lines, Font font, Component text, int maxWidth, int color) {
        font.split(text, maxWidth).forEach(part -> lines.add(new Line(part, color)));
    }

    /** Le nombre n'est utile que s'il y en a plusieurs. */
    static Component describe(Journal.Line objective) {
        return objective.count() == 1 ? objective.text()
                : Component.translatable("cobblecopains.quest.objective.line", objective.text(), objective.progress(), objective.count());
    }
}
