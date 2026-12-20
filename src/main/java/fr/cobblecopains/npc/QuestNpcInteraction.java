package fr.cobblecopains.npc;

import com.cobblemon.mod.common.api.npc.configuration.NPCInteractConfiguration;
import com.cobblemon.mod.common.entity.npc.NPCEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * Ce qui se passe quand on clique sur un PNJ du mod. Dans le fichier du PNJ :
 * {@code "interaction": {"type": "cobblecopains_quests", "greeting": "npc.cobblecopains.guide.greeting"}}.
 * Les quêtes du PNJ sont trouvées toutes seules, à partir du champ {@code npc} de chaque quête.
 */
public final class QuestNpcInteraction implements NPCInteractConfiguration {
    public static final String TYPE = "cobblecopains_quests";

    /** Ce que dit le PNJ quand il n'a pas de quête. Rempli par Cobblemon à partir du fichier. */
    private String greeting = "cobblecopains.npc.greeting";

    /** À appeler côté client et côté serveur, car Cobblemon envoie les PNJ au client. */
    public static void register() {
        NPCInteractConfiguration.Companion.register(TYPE, Component.translatable("cobblecopains.npc.interaction"), QuestNpcInteraction.class);
    }

    @Override
    public String getType() {
        return TYPE;
    }

    @Override
    public boolean interact(NPCEntity npc, ServerPlayer player) {
        NpcDialogue.open(player, npc, greeting);
        return true;
    }

    @Override
    public void encode(RegistryFriendlyByteBuf buffer) {
        buffer.writeUtf(greeting);
    }

    @Override
    public void decode(RegistryFriendlyByteBuf buffer) {
        greeting = buffer.readUtf();
    }

    @Override
    public void writeToNBT(CompoundTag tag) {
        tag.putString("greeting", greeting);
    }

    @Override
    public void readFromNBT(CompoundTag tag) {
        greeting = tag.getString("greeting");
    }

    @Override
    public boolean isDifferentTo(NPCInteractConfiguration other) {
        return !(other instanceof QuestNpcInteraction interaction) || !interaction.greeting.equals(greeting);
    }
}
