package fr.cobblecopains.npc;

import com.cobblemon.mod.common.api.npc.configuration.NPCInteractConfiguration;
import com.cobblemon.mod.common.entity.npc.NPCEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

/**
 * Ce qui se passe quand on clique sur un PNJ du mod. Dans le fichier du PNJ :
 * {@code "interaction": {"type": "cobblecopains_quests", "greeting": "npc.cobblecopains.guide.greeting"}}.
 * Les quêtes du PNJ sont trouvées toutes seules, à partir du champ {@code npc} de chaque quête.
 * Pour un PNJ créé en jeu, elle retient aussi de quel PNJ il s'agit : voir {@link NpcProfiles}.
 */
public final class QuestNpcInteraction implements NPCInteractConfiguration {
    public static final String TYPE = "cobblecopains_quests";

    /** Ce que dit le PNJ quand il n'a pas de quête. Rempli par Cobblemon à partir du fichier. */
    private String greeting = "cobblecopains.npc.greeting";
    /** Vide pour un PNJ des fichiers du mod. */
    private String profile = "";
    private int version;

    /** À appeler côté client et côté serveur, car Cobblemon envoie les PNJ au client. */
    public static void register() {
        NPCInteractConfiguration.Companion.register(TYPE, Component.translatable("cobblecopains.npc.interaction"), QuestNpcInteraction.class);
    }

    static QuestNpcInteraction of(ResourceLocation profile, int version) {
        QuestNpcInteraction interaction = new QuestNpcInteraction();
        interaction.profile = profile.toString();
        interaction.version = version;
        return interaction;
    }

    @Nullable
    ResourceLocation profile() {
        return profile.isEmpty() ? null : ResourceLocation.tryParse(profile);
    }

    int version() {
        return version;
    }

    @Override
    public String getType() {
        return TYPE;
    }

    @Override
    public boolean interact(NPCEntity npc, ServerPlayer player) {
        NpcProfiles.refresh(npc);
        NpcDialogue.open(player, npc, greeting(player));
        return true;
    }

    private MutableComponent greeting(ServerPlayer player) {
        NpcProfiles.Entry created = profile() != null ? NpcProfiles.get(profile()) : null;
        return created != null && !created.profile().greeting().isBlank()
                ? created.profile().greeting().forPlayer(player)
                : Component.translatable(greeting);
    }

    @Override
    public void encode(RegistryFriendlyByteBuf buffer) {
        buffer.writeUtf(greeting);
        buffer.writeUtf(profile);
        buffer.writeInt(version);
    }

    @Override
    public void decode(RegistryFriendlyByteBuf buffer) {
        greeting = buffer.readUtf();
        profile = buffer.readUtf();
        version = buffer.readInt();
    }

    @Override
    public void writeToNBT(CompoundTag tag) {
        tag.putString("greeting", greeting);
        tag.putString("profile", profile);
        tag.putInt("version", version);
    }

    @Override
    public void readFromNBT(CompoundTag tag) {
        greeting = tag.getString("greeting");
        profile = tag.getString("profile");
        version = tag.getInt("version");
    }

    @Override
    public boolean isDifferentTo(NPCInteractConfiguration other) {
        return !(other instanceof QuestNpcInteraction interaction) || !interaction.greeting.equals(greeting)
                || !interaction.profile.equals(profile) || interaction.version != version;
    }
}
