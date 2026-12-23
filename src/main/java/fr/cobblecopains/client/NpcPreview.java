package fr.cobblecopains.client;

import com.cobblemon.mod.common.api.npc.NPCClass;
import com.cobblemon.mod.common.api.npc.NPCClasses;
import com.cobblemon.mod.common.entity.npc.NPCEntity;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import fr.cobblecopains.npc.NpcLook;
import fr.cobblecopains.npc.NpcProfile;
import fr.cobblecopains.npc.NpcProfiles;
import fr.cobblecopains.npc.NpcSkin;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.entity.LivingEntity;

/** Montre le PNJ dans le formulaire, comme il sera en jeu. Il n'existe pas dans le monde. */
final class NpcPreview {
    /** Loin de tout : les étincelles d'un Enderman ne doivent pas apparaître à côté d'un joueur. */
    private static final int HIDDEN_HEIGHT = 10_000;

    private final NPCEntity npc;

    NpcPreview(byte[] skin, NpcProfile profile) {
        npc = new NPCEntity(Minecraft.getInstance().level);
        NPCClass base = NPCClasses.getByIdentifier(NpcProfiles.BASE);
        if (base != null) {
            npc.setNpc(base);
            // Cobblemon ne choisit le modèle que côté serveur
            npc.setForcedResourceIdentifier(base.getResourceIdentifier());
        }
        npc.setPos(0, HIDDEN_HEIGHT, 0);
        npc.setHideNameTag(true);
        NpcSkin.apply(npc, profile.look().isEmpty() ? skin : NpcSkin.NONE, profile.slim());
        // Toujours à la même échelle, pour voir aussi bien un insecte qu'un géant
        NpcLook.apply(npc, profile.look(), 1);
        NpcProfiles.equip(npc, profile);
    }

    void tick() {
        NpcBodies.tick(npc);
    }

    /** Sa hauteur en blocs, à sa taille normale. */
    float height() {
        LivingEntity creature = NpcBodies.of(npc);
        return creature == null ? npc.getBbHeight() : creature.getBbHeight();
    }

    void render(GuiGraphics graphics, int left, int top, int right, int bottom, int mouseX, int mouseY) {
        graphics.fill(left, top, right, bottom, 0xFF505050);
        graphics.fill(left + 1, top + 1, right - 1, bottom - 1, 0xFF181820);
        LivingEntity creature = NpcBodies.of(npc);
        float width = creature == null ? npc.getBbWidth() : creature.getBbWidth();
        // Les oreilles, la queue ou les ailes d'un Pokémon dépassent souvent de sa taille officielle
        float room = creature instanceof PokemonEntity ? 0.55F : 0.71F;
        float zoom = Math.min((bottom - top) * room / height(), (right - left) * room / width);
        InventoryScreen.renderEntityInInventoryFollowsMouse(graphics, left + 1, top + 1, right - 1, bottom - 1,
                Math.max(1, (int) zoom), 0.0625F, mouseX, mouseY, npc);
    }
}
