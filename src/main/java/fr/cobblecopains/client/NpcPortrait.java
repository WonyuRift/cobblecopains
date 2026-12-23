package fr.cobblecopains.client;

import com.cobblemon.mod.common.client.gui.dialogue.DialogueRenderableSpeaker;
import com.cobblemon.mod.common.client.gui.dialogue.DialogueScreen;
import com.cobblemon.mod.common.client.gui.dialogue.ReferenceRenderableFace;
import com.cobblemon.mod.common.client.gui.dialogue.widgets.DialoguePortraitWidget;
import com.cobblemon.mod.common.entity.npc.NPCEntity;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.client.event.ScreenEvent;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Le portrait d'un PNJ qui ressemble à une créature de Minecraft. La boîte de dialogue de Cobblemon ne sait montrer que ses
 * personnages et ses Pokémon : on dessine le nôtre par-dessus.
 */
final class NpcPortrait {
    private static final int BORDER = 3;
    /** Devant l'image de Cobblemon. */
    private static final int DEPTH = 300;

    private NpcPortrait() {
    }

    static void render(ScreenEvent.Render.Post event) {
        if (!(event.getScreen() instanceof DialogueScreen screen)) {
            return;
        }
        DialogueRenderableSpeaker speaker = screen.getSpeakers().get(screen.getDialogueDTO().getCurrentPageDTO().getSpeaker());
        if (speaker == null || !(speaker.getFace() instanceof ReferenceRenderableFace face) || !(face.getEntity() instanceof NPCEntity npc)) {
            return;
        }
        LivingEntity creature = NpcBodies.of(npc);
        if (creature == null) {
            return;
        }
        DialoguePortraitWidget widget = screen.getDialoguePortraitWidget();
        // Le portrait est à droite du texte, comme celui de tous nos PNJ
        int left = widget.getX() + DialogueScreen.BOX_WIDTH + DialogueScreen.PORTRAIT_WIDTH - 1;
        draw(event.getGuiGraphics(), creature, left + BORDER, widget.getY() + BORDER, left + widget.getWidth() - BORDER, widget.getY() + widget.getHeight() - BORDER);
    }

    private static void draw(GuiGraphics graphics, LivingEntity creature, int left, int top, int right, int bottom) {
        float width = creature.getBbWidth();
        float height = creature.getBbHeight();
        // Tout le corps s'il est bas, la tête et les épaules s'il est grand
        float zoom = (right - left) * 0.8F / Math.max(width, Math.min(height, width * 1.5F));
        float feet = Math.max(top + 4 + height * zoom, (top + bottom + height * zoom) / 2);
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, DEPTH);
        graphics.fill(left, top, right, bottom, 0xFF2B2B33);
        graphics.enableScissor(left, top, right, bottom);
        NpcBodies.face(creature, 200, 200, 200, 200, 0, 0, 1);
        InventoryScreen.renderEntityInInventory(graphics, (left + right) / 2F, feet, zoom, new Vector3f(), new Quaternionf().rotateZ((float) Math.PI), null, creature);
        graphics.disableScissor();
        graphics.pose().popPose();
    }
}
