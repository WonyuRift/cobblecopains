package fr.cobblecopains.client;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

/**
 * Une liste d'éléments à choisir, sur deux lignes chacun.
 *
 * @param <K> ce que représente un élément
 */
final class LineList<K> extends ObjectSelectionList<LineList<K>.Line> {
    static final int GRAY = 0x909090;
    private static final int LINE_HEIGHT = 26;
    private static final long DOUBLE_CLICK_MILLIS = 250L;

    private final Font font;
    private final Consumer<K> selected;
    private final Runnable doubleClicked;

    LineList(Minecraft minecraft, int left, int top, int width, int height, Consumer<K> selected, Runnable doubleClicked) {
        super(minecraft, width, height, top, LINE_HEIGHT);
        font = minecraft.font;
        this.selected = selected;
        this.doubleClicked = doubleClicked;
        setX(left);
    }

    /** @param note écrit à droite du nom, s'il reste de la place */
    void add(K key, Component name, int color, Component details, int detailsColor, String note) {
        addEntry(new Line(key, name, color, details, detailsColor, note));
    }

    /** Choisit un élément sans prévenir l'écran. */
    void select(@Nullable K key) {
        super.setSelected(children().stream().filter(line -> line.key.equals(key)).findFirst().orElse(null));
    }

    @Nullable
    K selectedKey() {
        return getSelected() == null ? null : getSelected().key;
    }

    @Override
    public void setSelected(@Nullable Line line) {
        super.setSelected(line);
        if (line != null) {
            selected.accept(line.key);
        }
    }

    @Override
    public int getRowWidth() {
        return width - 14;
    }

    @Override
    protected int getScrollbarPosition() {
        return getRight() - 6;
    }

    final class Line extends ObjectSelectionList.Entry<Line> {
        private final K key;
        private final Component name;
        private final int color;
        private final Component details;
        private final int detailsColor;
        private final String note;
        private long lastClick;

        private Line(K key, Component name, int color, Component details, int detailsColor, String note) {
            this.key = key;
            this.name = name;
            this.color = color;
            this.details = details;
            this.detailsColor = detailsColor;
            this.note = note;
        }

        K key() {
            return key;
        }

        @Override
        public Component getNarration() {
            return name;
        }

        @Override
        public void render(GuiGraphics graphics, int index, int top, int left, int width, int height, int mouseX, int mouseY,
                           boolean hovered, float partialTick) {
            graphics.drawString(font, cut(name, width - 6), left + 3, top + 2, color);
            graphics.drawString(font, cut(details, width - 6), left + 3, top + 12, detailsColor);
            int noteX = left + width - 6 - font.width(note);
            if (noteX > left + 3 + font.width(name) + 6) {
                graphics.drawString(font, note, noteX, top + 2, 0x707070);
            }
        }

        private FormattedCharSequence cut(Component text, int maxWidth) {
            if (font.width(text) <= maxWidth) {
                return text.getVisualOrderText();
            }
            FormattedText start = font.substrByWidth(text, maxWidth - font.width(CommonComponents.ELLIPSIS));
            return Language.getInstance().getVisualOrder(FormattedText.composite(start, CommonComponents.ELLIPSIS));
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (Util.getMillis() - lastClick < DOUBLE_CLICK_MILLIS) {
                doubleClicked.run();
            }
            lastClick = Util.getMillis();
            return true;
        }
    }
}
