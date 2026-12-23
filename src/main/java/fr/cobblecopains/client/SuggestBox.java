package fr.cobblecopains.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.Comparator;
import java.util.List;

/** Un champ qui propose des noms pendant qu'on écrit. La liste est dessinée par {@link FormScreen}, par-dessus le reste. */
final class SuggestBox extends EditBox {
    private static final int SHOWN = 6;
    private static final int ROW_HEIGHT = 12;
    /** Une liste plus courte est montrée en entier dès qu'on clique sur le champ. */
    private static final int SHORT_LIST = 50;
    private static final int UNKNOWN_COLOR = 0xFF7070;

    /** Ce qui est écrit dans le champ, gardé par le formulaire quand l'écran change. */
    static final class Pick {
        private String text = "";
        @Nullable
        private ResourceLocation id;

        static Pick of(ResourceLocation id, List<Choice> choices) {
            Pick pick = new Pick();
            pick.id = id;
            pick.text = choices.stream().filter(choice -> choice.id().equals(id)).map(Choice::label).findFirst().orElse(id.toString());
            return pick;
        }

        void set(Choice choice) {
            id = choice.id();
            text = choice.label();
        }

        @Nullable
        ResourceLocation id() {
            return id;
        }

        String text() {
            return text;
        }

        /** @param original l'objet de départ, à garder tel quel si c'est toujours le même */
        ItemStack toItem(ItemStack original) {
            ItemStack item = id == null ? ItemStack.EMPTY : new ItemStack(BuiltInRegistries.ITEM.get(id));
            return original.is(item.getItem()) ? original : item;
        }

        boolean isEmpty() {
            return text.isBlank();
        }

        /** Vrai si le texte écrit ne correspond à rien. */
        boolean isUnknown() {
            return !isEmpty() && id == null;
        }
    }

    private final Font font;
    private final List<Choice> choices;
    private final Pick pick;
    private final Runnable changed;
    private List<Choice> shown = List.of();
    private int highlighted;

    SuggestBox(Font font, int x, int y, int width, int height, Component name, List<Choice> choices, Pick pick, Runnable changed) {
        super(font, x, y, width, height, name);
        this.font = font;
        this.choices = choices;
        this.pick = pick;
        this.changed = changed;
        setMaxLength(100);
        setValue(pick.text);
        moveCursorToStart(false);
        updateColor();
        setResponder(this::onTyped);
    }

    private void onTyped(String value) {
        pick.text = value;
        String simplified = Choice.simplify(value);
        List<Choice> named = value.isBlank() ? List.of() : choices.stream().filter(choice -> choice.isNamed(simplified)).toList();
        pick.id = named.isEmpty() ? null : named.getFirst().id();
        // Deux mods peuvent avoir un objet du même nom : on laisse choisir
        shown = named.size() == 1 ? List.of() : find(simplified);
        highlighted = 0;
        updateColor();
        changed.run();
    }

    private List<Choice> find(String simplified) {
        if (simplified.isEmpty() && choices.size() > SHORT_LIST) {
            return List.of();
        }
        return choices.stream().filter(choice -> choice.contains(simplified))
                .sorted(Comparator.comparing((Choice choice) -> !choice.startsWith(simplified))).limit(SHOWN).toList();
    }

    private void choose(Choice choice) {
        setValue(choice.label());
        pick.id = choice.id();
        shown = List.of();
        updateColor();
        moveCursorToStart(false);
    }

    private void updateColor() {
        setTextColor(pick.isUnknown() ? UNKNOWN_COLOR : DEFAULT_TEXT_COLOR);
    }

    @Override
    public void setFocused(boolean focused) {
        super.setFocused(focused);
        // Appelé aussi par le constructeur du parent, avant que nos champs existent
        if (choices != null) {
            shown = focused && pick.id == null ? find(Choice.simplify(pick.text)) : List.of();
            highlighted = 0;
        }
    }

    boolean isOpen() {
        return isFocused() && !shown.isEmpty();
    }

    boolean keyPressedInList(int keyCode) {
        switch (keyCode) {
            case GLFW.GLFW_KEY_DOWN -> highlighted = (highlighted + 1) % shown.size();
            case GLFW.GLFW_KEY_UP -> highlighted = (highlighted + shown.size() - 1) % shown.size();
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER, GLFW.GLFW_KEY_TAB -> choose(shown.get(highlighted));
            case GLFW.GLFW_KEY_ESCAPE -> shown = List.of();
            default -> {
                return false;
            }
        }
        return true;
    }

    boolean mouseClickedInList(double mouseX, double mouseY) {
        int row = rowAt(mouseX, mouseY);
        if (row < 0) {
            return false;
        }
        playDownSound(Minecraft.getInstance().getSoundManager());
        choose(shown.get(row));
        return true;
    }

    void renderList(GuiGraphics graphics, int mouseX, int mouseY) {
        int top = listTop();
        int hovered = rowAt(mouseX, mouseY);
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 400);
        graphics.fill(getX(), top, getX() + width, top + shown.size() * ROW_HEIGHT + 2, 0xFFA0A0A0);
        graphics.fill(getX() + 1, top + 1, getX() + width - 1, top + shown.size() * ROW_HEIGHT + 1, 0xFF101018);
        for (int i = 0; i < shown.size(); i++) {
            Choice choice = shown.get(i);
            int y = top + 1 + i * ROW_HEIGHT;
            if (i == (hovered >= 0 ? hovered : highlighted)) {
                graphics.fill(getX() + 1, y, getX() + width - 1, y + ROW_HEIGHT, 0xFF3A4A7A);
            }
            int textX = getX() + 4;
            if (!choice.icon().isEmpty()) {
                renderIcon(graphics, choice.icon(), textX - 2, y);
                textX += 12;
            }
            int labelEnd = textX + font.width(choice.label());
            graphics.drawString(font, font.plainSubstrByWidth(choice.label(), getX() + width - 4 - textX), textX, y + 2, 0xFFFFFF);
            // L'identifiant, s'il reste de la place : il départage deux objets du même nom
            String id = choice.id().toString();
            int idX = getX() + width - 4 - font.width(id);
            if (idX > labelEnd + 6) {
                graphics.drawString(font, id, idX, y + 2, 0x808080);
            }
        }
        graphics.pose().popPose();
    }

    static void renderIcon(GuiGraphics graphics, ItemStack icon, int x, int y) {
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0);
        graphics.pose().scale(0.75F, 0.75F, 1);
        graphics.renderFakeItem(icon, 0, 0);
        graphics.pose().popPose();
    }

    private int listTop() {
        int height = shown.size() * ROW_HEIGHT + 2;
        int below = getY() + getHeight() + 1;
        return below + height <= Minecraft.getInstance().getWindow().getGuiScaledHeight() ? below : getY() - 1 - height;
    }

    private int rowAt(double mouseX, double mouseY) {
        int row = (int) Math.floor((mouseY - listTop() - 1) / ROW_HEIGHT);
        return isOpen() && mouseX >= getX() && mouseX < getX() + width && row >= 0 && row < shown.size() ? row : -1;
    }
}
