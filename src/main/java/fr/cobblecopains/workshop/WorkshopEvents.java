package fr.cobblecopains.workshop;

import com.cobblemon.mod.common.entity.npc.NPCEntity;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import fr.cobblecopains.Cobblecopains;
import fr.cobblecopains.npc.NpcProfiles;
import fr.cobblecopains.quest.QuestManager;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Ouvre l'atelier ({@code /atelier}, ou accroupi et clic droit sur un PNJ en créatif) et charge ce qu'il a créé. */
public final class WorkshopEvents {
    private WorkshopEvents() {
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener((RegisterCommandsEvent event) -> registerCommand(event.getDispatcher()));
        gameBus.addListener((ServerAboutToStartEvent event) -> load(event.getServer()));
        gameBus.addListener((ServerStoppedEvent event) -> {
            // En solo, le monde suivant ne doit pas voir les PNJ et les quêtes de celui-ci
            NpcProfiles.clear();
            QuestManager.clearWorld();
        });
        gameBus.addListener((OnDatapackSyncEvent event) -> {
            // Sans joueur précis, l'événement vient de /reload
            if (event.getPlayer() == null) {
                load(event.getPlayerList().getServer());
                QuestManager.logProblems(event.getPlayerList().getServer());
            }
        });
        gameBus.addListener(WorkshopEvents::onJoin);
        gameBus.addListener(WorkshopEvents::onClick);
    }

    private static void load(MinecraftServer server) {
        NpcProfiles.load(server);
        QuestManager.loadWorld(server);
    }

    private static void registerCommand(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(command("atelier"));
        dispatcher.register(command("workshop"));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> command(String name) {
        return Commands.literal(name).requires(source -> source.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(context -> {
            WorkshopService.open(context.getSource().getPlayerOrException());
            return 1;
        });
    }

    /** Un PNJ a pu être modifié ou supprimé pendant que sa zone n'était pas chargée. */
    private static void onJoin(EntityJoinLevelEvent event) {
        if (event.getEntity() instanceof NPCEntity npc && event.getLevel().getServer() != null && !event.getLevel().isClientSide()) {
            ResourceLocation profile = NpcProfiles.profileOf(npc);
            if (profile != null && NpcProfiles.isDeleted(event.getLevel().getServer(), profile)) {
                event.setCanceled(true);
            } else {
                NpcProfiles.refresh(npc);
                // Cobblemon relit la taille d'un PNJ enregistré, mais oublie de l'appliquer
                npc.refreshDimensions();
            }
        }
    }

    private static void onClick(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(event.getTarget() instanceof NPCEntity npc)
                || event.getHand() != InteractionHand.MAIN_HAND || !player.isCreative() || !player.isSecondaryUseActive()
                || !WorkshopService.isAllowed(player) || !npc.getNpc().getId().getNamespace().equals(Cobblecopains.MOD_ID)) {
            return;
        }
        ResourceLocation profile = NpcProfiles.profileOf(npc);
        if (profile != null && NpcProfiles.get(profile) != null) {
            WorkshopService.edit(player, profile);
        } else {
            player.sendSystemMessage(Component.translatable("cobblecopains.workshop.error.from_mod").withStyle(ChatFormatting.RED));
        }
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
    }
}
