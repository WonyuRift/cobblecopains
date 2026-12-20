package fr.cobblecopains.quest;

import com.cobblemon.mod.common.api.Priority;
import com.cobblemon.mod.common.api.battles.model.actor.BattleActor;
import com.cobblemon.mod.common.api.events.CobblemonEvents;
import com.cobblemon.mod.common.api.events.battles.BattleFaintedEvent;
import com.cobblemon.mod.common.api.events.battles.BattleVictoryEvent;
import com.cobblemon.mod.common.api.events.berry.BerryHarvestEvent;
import com.cobblemon.mod.common.api.events.farming.ApricornHarvestEvent;
import com.cobblemon.mod.common.api.events.fishing.BobberSpawnPokemonEvent;
import com.cobblemon.mod.common.api.events.pokemon.PokemonCapturedEvent;
import com.cobblemon.mod.common.api.events.pokemon.evolution.EvolutionCompleteEvent;
import com.cobblemon.mod.common.battles.actor.PlayerBattleActor;
import com.cobblemon.mod.common.battles.actor.PokemonBattleActor;
import com.cobblemon.mod.common.entity.npc.NPCBattleActor;
import com.cobblemon.mod.common.pokemon.Pokemon;
import fr.cobblecopains.npc.NpcProfiles;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stat;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.StatAwardEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** Relie le moteur de quêtes à ce qui se passe en jeu. */
public final class QuestEvents {
    private static final int JOURNAL_TICKS = 10;
    private static final int SECOND_TICKS = 20;
    private static final int MAX_PLACED = 10_000;

    /** Les derniers blocs posés par des joueurs : poser puis casser le même bloc ne doit pas remplir un objectif. */
    private static final Map<ResourceKey<Level>, LongLinkedOpenHashSet> PLACED = new HashMap<>();

    private QuestEvents() {
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener((AddReloadListenerEvent event) -> event.addListener(new QuestManager()));
        gameBus.addListener((RegisterCommandsEvent event) -> {
            QuestCommand.register(event.getDispatcher());
            GroupCommand.register(event.getDispatcher());
        });
        gameBus.addListener((ServerStartedEvent event) -> QuestManager.logProblems(event.getServer()));
        gameBus.addListener((ServerStoppedEvent event) -> PLACED.clear());

        gameBus.addListener(QuestEvents::onTick);
        gameBus.addListener((PlayerEvent.PlayerLoggedInEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                QuestService.joinGroup(player);
            }
        });
        gameBus.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                Journal.forget(player);
            }
        });

        // En dernier : un autre mod a pu empêcher l'action, par exemple dans une zone protégée
        gameBus.addListener(EventPriority.LOWEST, QuestEvents::onPlace);
        gameBus.addListener(EventPriority.LOWEST, QuestEvents::onBreak);
        gameBus.addListener(EventPriority.LOWEST, QuestEvents::onUse);
        gameBus.addListener(EventPriority.LOWEST, QuestEvents::onStat);

        CobblemonEvents.POKEMON_CAPTURED.subscribe(Priority.NORMAL, (Consumer<PokemonCapturedEvent>) event ->
                QuestService.advance(event.getPlayer(), 1, objective -> objective instanceof QuestObjective.Capture capture
                        && capture.filter().accepts(event.getPokemon())));
        CobblemonEvents.EVOLUTION_COMPLETE.subscribe(Priority.NORMAL, (Consumer<EvolutionCompleteEvent>) QuestEvents::onEvolution);
        CobblemonEvents.BATTLE_VICTORY.subscribe(Priority.NORMAL, (Consumer<BattleVictoryEvent>) QuestEvents::onVictory);
        CobblemonEvents.BATTLE_FAINTED.subscribe(Priority.NORMAL, (Consumer<BattleFaintedEvent>) QuestEvents::onFaint);
        CobblemonEvents.BERRY_HARVEST.subscribe(Priority.NORMAL, (Consumer<BerryHarvestEvent>) event ->
                harvested(event.getPlayer(), event.getState().getBlock()));
        CobblemonEvents.APRICORN_HARVESTED.subscribe(Priority.NORMAL, (Consumer<ApricornHarvestEvent>) event ->
                harvested(event.getPlayer(), event.getBlock().getBlock()));
        CobblemonEvents.BOBBER_SPAWN_POKEMON_POST.subscribe(Priority.NORMAL, (Consumer<BobberSpawnPokemonEvent.Post>) event ->
                fished(event.getBobber().getPlayerOwner(), 1));
    }

    private static void onTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            if (player.tickCount % SECOND_TICKS == 0) {
                QuestService.tick(player);
            }
            if (player.tickCount % JOURNAL_TICKS == 0) {
                Journal.update(player);
            }
        }
    }

    private static void onEvolution(EvolutionCompleteEvent event) {
        ServerPlayer player = event.getPokemon().getOwnerPlayer();
        if (player != null) {
            Pokemon before = event.getSourcePokemon();
            QuestService.advance(player, 1, objective -> objective instanceof QuestObjective.Evolve evolve && evolve.filter().accepts(before));
        }
    }

    private static void onVictory(BattleVictoryEvent event) {
        // Capturer le Pokémon adverse termine aussi le combat, mais ce n'est pas une victoire
        if (event.getWasWildCapture()) {
            return;
        }
        List<ResourceLocation> beaten = event.getLosers().stream().filter(NPCBattleActor.class::isInstance)
                .map(loser -> NpcProfiles.idOf(((NPCBattleActor) loser).getNpc())).toList();
        for (BattleActor winner : event.getWinners()) {
            ServerPlayer player = winner instanceof PlayerBattleActor actor ? actor.getEntity() : null;
            if (player != null) {
                QuestService.advance(player, 1, objective -> objective instanceof QuestObjective.Battle battle
                        && (battle.npc().isEmpty() || beaten.contains(battle.npc().get())));
            }
        }
    }

    private static void onFaint(BattleFaintedEvent event) {
        if (event.getKilled().getActor() instanceof PokemonBattleActor) {
            Pokemon wild = event.getKilled().getEffectedPokemon();
            for (ServerPlayer player : event.getBattle().getPlayers()) {
                QuestService.advance(player, 1, objective -> objective instanceof QuestObjective.Defeat defeat && defeat.filter().accepts(wild));
            }
        }
    }

    private static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            LongLinkedOpenHashSet placed = PLACED.computeIfAbsent(player.level().dimension(), dimension -> new LongLinkedOpenHashSet());
            placed.addAndMoveToLast(event.getPos().asLong());
            if (placed.size() > MAX_PLACED) {
                placed.removeFirstLong();
            }
        }
    }

    private static void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player)) {
            return;
        }
        BlockState state = event.getState();
        LongLinkedOpenHashSet placed = PLACED.get(player.level().dimension());
        boolean wasPlaced = placed != null && placed.remove(event.getPos().asLong());
        if (Crops.isCrop(state.getBlock())) {
            if (Crops.isRipe(state) && !Crops.tellsWhenHarvested(state.getBlock())) {
                harvested(player, state.getBlock());
            }
        } else if (!wasPlaced && (player.isCreative() || player.hasCorrectToolForDrops(state, player.level(), event.getPos()))) {
            QuestService.advance(player, 1, objective -> objective instanceof QuestObjective.Mine mine && mine.accepts(state));
        }
    }

    /** Certaines plantes se récoltent d'un clic, comme les baies sucrées : on regarde après si elles ont rajeuni. */
    private static void onUse(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getHand() != InteractionHand.MAIN_HAND) {
            return;
        }
        BlockPos pos = event.getPos();
        BlockState before = player.level().getBlockState(pos);
        if (Crops.isCrop(before.getBlock()) && !Crops.tellsWhenHarvested(before.getBlock())) {
            player.server.tell(new TickTask(player.server.getTickCount(), () -> {
                if (Crops.hasRegrown(before, player.level().getBlockState(pos))) {
                    harvested(player, before.getBlock());
                }
            }));
        }
    }

    /** Les statistiques de Minecraft comptent juste, même quand l'inventaire est plein ou avec la table d'un autre mod. */
    private static void onStat(StatAwardEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        Stat<?> stat = event.getStat();
        int added = event.getValue() - player.getStats().getValue(stat);
        if (added <= 0) {
            return;
        }
        if (stat.getType() == Stats.ITEM_CRAFTED) {
            Item item = (Item) stat.getValue();
            QuestService.advance(player, added, objective -> objective instanceof QuestObjective.Craft craft && craft.item() == item);
        } else if (stat.getType() == Stats.CUSTOM && Stats.FISH_CAUGHT.equals(stat.getValue())) {
            fished(player, added);
        }
    }

    private static void harvested(ServerPlayer player, Block crop) {
        QuestService.advance(player, 1, objective -> objective instanceof QuestObjective.Harvest harvest && harvest.accepts(crop));
    }

    private static void fished(Player fisher, int count) {
        if (fisher instanceof ServerPlayer player) {
            QuestService.advance(player, count, objective -> objective instanceof QuestObjective.Fish);
        }
    }
}
