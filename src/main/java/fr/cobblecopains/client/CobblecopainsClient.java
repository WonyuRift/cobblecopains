package fr.cobblecopains.client;

import com.cobblemon.mod.common.CobblemonEntities;
import com.cobblemon.mod.common.entity.npc.NPCEntity;
import com.mojang.blaze3d.platform.InputConstants;
import fr.cobblecopains.Cobblecopains;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.util.ObfuscationReflectionHelper;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import org.lwjgl.glfw.GLFW;

/** La partie du mod qui n'existe que dans le jeu du joueur, pas sur un serveur. */
@Mod(value = Cobblecopains.MOD_ID, dist = Dist.CLIENT)
public final class CobblecopainsClient {
    static final KeyMapping JOURNAL_KEY = new KeyMapping("key.cobblecopains.journal", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_J,
            "key.categories.cobblecopains");

    /** Recréé par Minecraft quand les textures sont rechargées. */
    private static NpcBodies bodies;

    public CobblecopainsClient(IEventBus modEventBus) {
        modEventBus.addListener((RegisterKeyMappingsEvent event) -> event.register(JOURNAL_KEY));
        modEventBus.addListener((RegisterGuiLayersEvent event) ->
                event.registerAbove(VanillaGuiLayers.SCOREBOARD_SIDEBAR, Cobblecopains.id("tracked_quest"), QuestHud::render));
        modEventBus.addListener(CobblecopainsClient::addLayers);

        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> onTick());
        NeoForge.EVENT_BUS.addListener(CobblecopainsClient::drawNpc);
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> ClientJournal.clear());
        NeoForge.EVENT_BUS.addListener((EntityTickEvent.Post event) -> {
            if (event.getEntity() instanceof NPCEntity npc && npc.level().isClientSide()) {
                NpcBodies.tick(npc);
            }
        });
        NeoForge.EVENT_BUS.addListener(NpcPortrait::render);
    }

    private static void onTick() {
        ClientJournal.tick();
        while (JOURNAL_KEY.consumeClick()) {
            if (Minecraft.getInstance().player != null) {
                Minecraft.getInstance().setScreen(new JournalScreen());
            }
        }
    }

    private static void addLayers(EntityRenderersEvent.AddLayers event) {
        EntityRenderer<NPCEntity> renderer = event.getRenderer(CobblemonEntities.NPC);
        if (renderer instanceof com.cobblemon.mod.common.client.render.npc.NPCRenderer npcs) {
            npcs.addLayer(new NpcEquipmentLayer(npcs, event.getContext()));
        }
        bodies = new NpcBodies(event.getContext());
    }

    /** Un PNJ qui ressemble à une créature n'est pas dessiné par Cobblemon. */
    private static void drawNpc(RenderLivingEvent.Pre<?, ?> event) {
        if (!(event.getEntity() instanceof NPCEntity npc)) {
            return;
        }
        if (npc.getScale() != 1) {
            // Cobblemon compte deux fois la taille dans l'ombre : celle d'un géant couvrirait tout le village
            ObfuscationReflectionHelper.setPrivateValue(EntityRenderer.class, event.getRenderer(), npc.getBbWidth() / 1.5F / npc.getScale(), "shadowRadius");
        }
        if (NpcBodies.of(npc) != null) {
            bodies.render(npc, npc.getViewYRot(event.getPartialTick()), event.getPartialTick(), event.getPoseStack(), event.getMultiBufferSource(), event.getPackedLight());
            event.setCanceled(true);
        }
    }
}
