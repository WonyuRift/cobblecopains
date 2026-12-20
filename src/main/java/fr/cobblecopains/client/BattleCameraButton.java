package fr.cobblecopains.client;

import com.cobblemon.mod.common.client.gui.battle.BattleGUI;
import com.cobblemon.mod.common.client.gui.battle.widgets.BattleMessagePane;
import fr.cobblecopains.Cobblecopains;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.event.ScreenEvent;

import java.util.Locale;

/** Le bouton qui change la caméra de combat, au-dessus des messages. */
final class BattleCameraButton extends AbstractButton {
    private final BattleMessagePane messages;

    private BattleCameraButton(BattleMessagePane messages) {
        super(0, 0, 118, 16, Component.empty());
        this.messages = messages;
        update();
    }

    static void addTo(ScreenEvent.Init.Post event) {
        if (event.getScreen() instanceof BattleGUI gui) {
            gui.children().stream().filter(BattleMessagePane.class::isInstance).findFirst()
                    .ifPresent(messages -> event.addListener(new BattleCameraButton((BattleMessagePane) messages)));
        }
    }

    private void update() {
        String view = "cobblecopains.battle_camera." + BattleCamera.VIEW.get().name().toLowerCase(Locale.ROOT);
        setMessage(Component.translatable("cobblecopains.battle_camera", Component.translatable(view)));
        Component help = Component.translatable(view + ".help");
        setTooltip(Tooltip.create(BattleCamera.VIEW.get() == BattleCamera.View.NORMAL ? help
                : help.copy().append("\n").append(Component.translatable("cobblecopains.battle_camera.mouse").withStyle(ChatFormatting.GRAY))));
    }

    @Override
    public void onPress() {
        BattleCamera.nextView();
        update();
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // Le cadre des messages peut s'agrandir
        setPosition(messages.getX() + messages.getWidth() + 16 - getWidth(), messages.getY() - 8 - getHeight());
        graphics.blitSprite(Cobblecopains.id("battle_camera" + (isHovered() ? "_highlighted" : "")), getX(), getY(), getWidth(), getHeight());
        graphics.drawCenteredString(Minecraft.getInstance().font, getMessage(), getX() + (getWidth() + 14) / 2, getY() + 4, 0xFFFFFF);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}
