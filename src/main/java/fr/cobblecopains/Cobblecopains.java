package fr.cobblecopains;

import com.mojang.logging.LogUtils;
import fr.cobblecopains.attack.AttackKeyframe;
import fr.cobblecopains.attack.AttackPayload;
import fr.cobblecopains.attack.BattleFacing;
import fr.cobblecopains.attack.BattleWeather;
import fr.cobblecopains.attack.SkyPayload;
import fr.cobblecopains.integration.CobblemonIntegration;
import fr.cobblecopains.npc.QuestNpcInteraction;
import fr.cobblecopains.quest.Journal;
import fr.cobblecopains.quest.QuestEvents;
import fr.cobblecopains.registry.ModAttachments;
import fr.cobblecopains.registry.ModBlocks;
import fr.cobblecopains.registry.ModItems;
import fr.cobblecopains.workshop.WorkshopEvents;
import fr.cobblecopains.workshop.WorkshopPayloads;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

@Mod(Cobblecopains.MOD_ID)
public class Cobblecopains {
    /** Doit rester identique à {@code mod_id} dans gradle.properties. */
    public static final String MOD_ID = "cobblecopains";
    public static final Logger LOGGER = LogUtils.getLogger();

    public Cobblecopains(IEventBus modEventBus) {
        ModBlocks.BLOCKS.register(modEventBus);
        ModItems.ITEMS.register(modEventBus);
        ModAttachments.ATTACHMENTS.register(modEventBus);

        modEventBus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(() -> {
            QuestNpcInteraction.register();
            AttackKeyframe.register();
        }));
        modEventBus.addListener(WorkshopPayloads::register);
        modEventBus.addListener(Journal::register);
        modEventBus.addListener(AttackPayload::register);
        modEventBus.addListener(SkyPayload::register);

        NeoForge.EVENT_BUS.addListener(CobblemonIntegration::onServerStarted);
        QuestEvents.register(NeoForge.EVENT_BUS);
        WorkshopEvents.register(NeoForge.EVENT_BUS);
        BattleFacing.register(NeoForge.EVENT_BUS);
        BattleWeather.register(NeoForge.EVENT_BUS);
    }

    /** Crée un identifiant {@code cobblecopains:path}. */
    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
