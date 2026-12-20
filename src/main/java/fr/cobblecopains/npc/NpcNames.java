package fr.cobblecopains.npc;

import com.cobblemon.mod.common.api.npc.NPCClass;
import com.cobblemon.mod.common.api.npc.NPCClasses;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** Le nom d'un PNJ, à partir de son identifiant. */
public final class NpcNames {
    private NpcNames() {
    }

    public static Component of(ResourceLocation npc) {
        NPCClass found = NPCClasses.getByIdentifier(npc);
        return found != null && !found.getNames().isEmpty() ? found.getNames().getFirst() : Component.literal(npc.toString());
    }
}
