package fr.cobblecopains.client;

import com.cobblemon.mod.common.api.npc.NPCClass;
import com.cobblemon.mod.common.api.npc.NPCClasses;
import com.cobblemon.mod.common.entity.npc.NPCEntity;
import fr.cobblecopains.npc.NpcProfile;
import fr.cobblecopains.npc.NpcProfiles;
import fr.cobblecopains.npc.NpcSkin;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;

/** Montre le PNJ dans le formulaire, comme il sera en jeu. Il n'existe pas dans le monde. */
final class NpcPreview {
    private final NPCEntity npc;

    NpcPreview(byte[] skin, NpcProfile profile) {
        npc = new NPCEntity(Minecraft.getInstance().level);
        NPCClass base = NPCClasses.getByIdentifier(NpcProfiles.BASE);
        if (base != null) {
            npc.setNpc(base);
            // Cobblemon ne choisit le modèle que côté serveur
            npc.setForcedResourceIdentifier(base.getResourceIdentifier());
        }
        npc.setHideNameTag(true);
        NpcSkin.apply(npc, skin, profile.slim());
        NpcProfiles.equip(npc, profile);
    }

    void render(GuiGraphics graphics, int left, int top, int right, int bottom, int mouseX, int mouseY) {
        graphics.fill(left, top, right, bottom, 0xFF505050);
        graphics.fill(left + 1, top + 1, right - 1, bottom - 1, 0xFF181820);
        InventoryScreen.renderEntityInInventoryFollowsMouse(graphics, left + 1, top + 1, right - 1, bottom - 1,
                (bottom - top) * 2 / 5, 0.0625F, mouseX, mouseY, npc);
    }
}
