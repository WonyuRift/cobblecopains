package fr.cobblecopains.registry;

import fr.cobblecopains.Cobblecopains;
import fr.cobblecopains.quest.QuestLog;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.function.Supplier;

/** Les données que le mod enregistre sur les joueurs. */
public final class ModAttachments {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, Cobblecopains.MOD_ID);

    public static final Supplier<AttachmentType<QuestLog>> QUEST_LOG = ATTACHMENTS.register("quest_log",
            () -> AttachmentType.builder(() -> new QuestLog()).serialize(QuestLog.CODEC).copyOnDeath().build());

    private ModAttachments() {
    }
}
