package fr.cobblecopains.registry;

import fr.cobblecopains.Cobblecopains;
import fr.cobblecopains.npc.NpcLook;
import fr.cobblecopains.quest.QuestLog;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.function.Supplier;

/** Les données que le mod enregistre sur les joueurs et les PNJ. */
public final class ModAttachments {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, Cobblecopains.MOD_ID);

    public static final Supplier<AttachmentType<QuestLog>> QUEST_LOG = ATTACHMENTS.register("quest_log",
            () -> AttachmentType.builder(() -> new QuestLog()).serialize(QuestLog.CODEC).copyOnDeath().build());

    /** L'apparence d'un PNJ, envoyée aux joueurs qui le voient. Absente s'il ressemble à un joueur. */
    public static final Supplier<AttachmentType<NpcLook>> NPC_LOOK = ATTACHMENTS.register("npc_look",
            () -> AttachmentType.<NpcLook>builder(() -> {
                throw new IllegalStateException("Pas d'apparence par défaut");
            }).serialize(NpcLook.CODEC).sync(NpcLook.STREAM_CODEC).build());

    private ModAttachments() {
    }
}
