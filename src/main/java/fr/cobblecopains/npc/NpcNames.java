package fr.cobblecopains.npc;

import com.cobblemon.mod.common.api.npc.NPCClass;
import com.cobblemon.mod.common.api.npc.NPCClasses;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** Le nom d'un PNJ, à partir de son identifiant. Il peut venir des fichiers du mod ou avoir été créé en jeu. */
public final class NpcNames {
    private NpcNames() {
    }

    public static boolean exists(ResourceLocation npc) {
        return NpcProfiles.get(npc) != null || NPCClasses.getByIdentifier(npc) != null;
    }

    public static Component of(ResourceLocation npc) {
        NpcProfiles.Entry created = NpcProfiles.get(npc);
        if (created != null) {
            return Component.literal(created.profile().name());
        }
        NPCClass found = NPCClasses.getByIdentifier(npc);
        return found != null && !found.getNames().isEmpty() ? found.getNames().getFirst() : Component.literal(npc.toString());
    }
}
