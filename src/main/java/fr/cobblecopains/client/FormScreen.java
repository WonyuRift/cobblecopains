package fr.cobblecopains.client;

import fr.cobblecopains.text.LocalizedText;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Un formulaire de l'atelier, avec des onglets et un bouton pour changer la langue des textes qu'on écrit.
 * Minecraft recrée les champs à chaque changement d'onglet ou de taille : les valeurs sont donc gardées à part.
 */
abstract class FormScreen extends Screen {
    private static final int MAX_WIDTH = 420;
    protected static final int FIELD_HEIGHT = 16;

    /** Un texte en cours d'écriture, dans les deux langues. */
    protected static final class Draft {
        private String fr;
        private String en;

        Draft(LocalizedText text) {
            fr = text.fr();
            en = text.en();
        }

        LocalizedText toText() {
            return new LocalizedText(fr.strip(), en.strip());
        }
    }

    private final Screen parent;
    private final List<Component> tabs;
    private final List<SuggestBox> suggestBoxes = new ArrayList<>();
    private final List<Button> saveButtons = new ArrayList<>();
    private int tab;
    private boolean french = ClientWorkshop.language().startsWith("fr");
    private boolean changed;
    private boolean waiting;
    @Nullable
    private Component message;

    protected int left;
    protected int right;
    protected int top;

    protected FormScreen(Component title, Screen parent, List<Component> tabs) {
        super(title);
        this.parent = parent;
        this.tabs = tabs;
    }

    protected abstract void initTab(int tab);

    protected abstract void initSaveButtons(int y);

    @Override
    protected void init() {
        suggestBoxes.clear();
        saveButtons.clear();
        int formWidth = Math.min(width - 16, MAX_WIDTH);
        left = (width - formWidth) / 2;
        right = left + formWidth;
        top = 44;

        int x = left;
        for (int i = 0; i < tabs.size(); i++) {
            int index = i;
            int tabWidth = font.width(tabs.get(i)) + 10;
            button(tabs.get(i), x, 20, tabWidth, () -> showTab(index)).active = i != tab;
            x += tabWidth + 2;
        }
        Button language = button(ClientWorkshop.text(french ? "french" : "english"), right - 56, 20, 56, () -> {
            french = !french;
            rebuildWidgets();
        });
        language.setTooltip(Tooltip.create(ClientWorkshop.text("language_tip")));

        initTab(tab);
        initSaveButtons(height - 22);
        saveButtons.forEach(button -> button.active = !waiting);
    }

    protected void showTab(int index) {
        tab = index;
        rebuildWidgets();
    }

    @Override
    protected void setInitialFocus() {
        // Pas de champ choisi d'avance : sa liste de propositions cacherait les autres
    }

    protected void change() {
        changed = true;
        // L'ancien message parle d'un problème peut-être déjà corrigé
        message = null;
    }

    protected Button button(Component label, int x, int y, int width, Runnable action) {
        return addRenderableWidget(Button.builder(label, button -> action.run()).bounds(x, y, width, 18).build());
    }

    protected void saveButton(Component label, int x, int y, int width, Runnable action) {
        saveButtons.add(button(label, x, y, width, action));
    }

    protected void cancelButton(int x, int y, int width) {
        button(CommonComponents.GUI_CANCEL, x, y, width, this::onClose);
    }

    protected void label(Component text, int x, int y) {
        addRenderableOnly((graphics, mouseX, mouseY, partialTick) -> graphics.drawString(font, text, x, y, 0xC0C0C0));
    }

    protected EditBox field(Component name, int x, int y, int width, int maxLength, String value, Consumer<String> change) {
        EditBox field = new EditBox(font, x, y, width, FIELD_HEIGHT, name);
        field.setMaxLength(maxLength);
        field.setValue(value);
        field.moveCursorToStart(false);
        field.setResponder(typed -> {
            change.accept(typed);
            change();
        });
        return addRenderableWidget(field);
    }

    protected EditBox numberField(Component name, int x, int y, int width, String value, Consumer<String> change) {
        EditBox field = field(name, x, y, width, 3, value, change);
        field.setFilter(typed -> typed.chars().allMatch(Character::isDigit));
        return field;
    }

    protected EditBox field(Component name, int x, int y, int width, int maxLength, Draft draft) {
        return field(name, x, y, width, maxLength, french ? draft.fr : draft.en, typed -> write(draft, typed));
    }

    /** @param example montré en gris quand le champ est vide */
    protected void area(Component name, Component example, int x, int y, int width, int height, Draft draft) {
        MultiLineEditBox area = new MultiLineEditBox(font, x, y, width, height,
                example.copy().withStyle(ChatFormatting.DARK_GRAY), name);
        area.setCharacterLimit(LocalizedText.MAX_LENGTH);
        area.setValue(french ? draft.fr : draft.en);
        area.setValueListener(typed -> {
            write(draft, typed);
            change();
        });
        addRenderableWidget(area);
    }

    protected SuggestBox suggestBox(Component name, int x, int y, int width, List<Choice> choices, SuggestBox.Pick pick) {
        SuggestBox box = new SuggestBox(font, x, y, width, FIELD_HEIGHT, name, choices, pick, this::change);
        box.setHint(name.copy().withStyle(ChatFormatting.DARK_GRAY));
        suggestBoxes.add(box);
        return addRenderableWidget(box);
    }

    private void write(Draft draft, String typed) {
        if (french) {
            draft.fr = typed;
        } else {
            draft.en = typed;
        }
    }

    /** @param send ce qui envoie la demande au serveur. Sa réponse ferme le formulaire, ou appelle {@link #refuse}. */
    protected void submit(Runnable send) {
        message = null;
        waiting = true;
        saveButtons.forEach(button -> button.active = false);
        send.run();
    }

    void refuse(Component reason) {
        message = reason.copy().withStyle(ChatFormatting.RED);
        waiting = false;
        saveButtons.forEach(button -> button.active = true);
    }

    protected void inform(Component information) {
        message = information;
    }

    @Override
    public void onClose() {
        if (!changed) {
            minecraft.setScreen(parent);
            return;
        }
        minecraft.setScreen(new ConfirmScreen(confirmed -> minecraft.setScreen(confirmed ? parent : this),
                ClientWorkshop.text("leave"), ClientWorkshop.text("leave_warning")));
    }

    @Override
    public boolean isPauseScreen() {
        // En pause, le serveur du jeu solo ne répondrait pas
        return false;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        SuggestBox open = openBox();
        return open != null && open.mouseClickedInList(mouseX, mouseY) || super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        SuggestBox open = openBox();
        return open != null && open.keyPressedInList(keyCode) || super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(font, title, width / 2, 7, 0xFFFFFF);
        if (message != null) {
            List<FormattedCharSequence> lines = font.split(message, right - left);
            for (int i = 0; i < Math.min(lines.size(), 2); i++) {
                graphics.drawCenteredString(font, lines.get(i), width / 2, height - 44 + i * 10, 0xFFFFFF);
            }
        }
        SuggestBox open = openBox();
        if (open != null) {
            open.renderList(graphics, mouseX, mouseY);
        }
    }

    @Nullable
    private SuggestBox openBox() {
        return suggestBoxes.stream().filter(SuggestBox::isOpen).findFirst().orElse(null);
    }
}
