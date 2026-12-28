package fr.cobblecopains.client;

import com.cobblemon.mod.common.client.gui.battle.BattleGUI;
import fr.cobblecopains.Cobblecopains;
import fr.cobblecopains.client.music.BattleMusic;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.event.ScreenEvent;

/** Le bouton du volume de la musique de combat, à gauche du bouton de la caméra. */
final class BattleMusicButton extends AbstractButton {
    /** Les crans du bouton, en pour cent : chaque clic passe au suivant. */
    private static final int[] STEPS = {100, 75, 50, 25, 0};
    private final BattleCameraButton camera;

    private BattleMusicButton(BattleCameraButton camera) {
        super(0, 0, 60, 16, Component.empty());
        this.camera = camera;
        setTooltip(Tooltip.create(Component.translatable("cobblecopains.battle_music.help")));
        update();
    }

    static void addTo(ScreenEvent.Init.Post event) {
        if (event.getScreen() instanceof BattleGUI) {
            event.getListenersList().stream().filter(BattleCameraButton.class::isInstance).findFirst()
                    .ifPresent(camera -> event.addListener(new BattleMusicButton((BattleCameraButton) camera)));
        }
    }

    private void update() {
        int volume = ClientConfig.BATTLE_MUSIC.get();
        setMessage(volume == 0 ? Component.translatable("cobblecopains.battle_music.off") : Component.literal(volume + " %"));
    }

    @Override
    public void onPress() {
        int volume = ClientConfig.BATTLE_MUSIC.get();
        int next = STEPS[0];
        // Le premier cran plus bas que le volume actuel ; après « coupée », on revient à 100 %
        for (int step : STEPS) {
            if (step < volume) {
                next = step;
                break;
            }
        }
        ClientConfig.BATTLE_MUSIC.set(volume == 0 ? STEPS[0] : next);
        ClientConfig.BATTLE_MUSIC.save();
        update();
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // Suit le bouton de la caméra, qui suit le cadre des messages
        setPosition(camera.getX() - 4 - getWidth(), camera.getY());
        graphics.blitSprite(Cobblecopains.id("battle_music" + (isHovered() ? "_highlighted" : "")), getX(), getY(), getWidth(), getHeight());
        int color = BattleMusic.volume() > 0 ? 0xFFFFFF : 0xA0A0A0;
        graphics.drawCenteredString(Minecraft.getInstance().font, getMessage(), getX() + (getWidth() + 14) / 2, getY() + 4, color);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}
